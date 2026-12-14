package com.securebank.queue;

import com.securebank.config.AppProperties;
import com.securebank.transaction.TransactionProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dispatcher (producer) and worker pool (consumers) around a bounded BlockingQueue.
 * The BlockingQueue is only a hand-off buffer. MySQL is the source of truth, so a
 * restart loses nothing: unfinished jobs are claimed again.
 */
@Slf4j
@Component
public class TransactionQueueEngine implements SmartLifecycle {
    public record Stats(boolean running, int workers, int buffered, int capacity, int processed, int errors) {}

    private final QueueJobService jobs;
    private final TransactionProcessor processor;
    private final AppProperties.Queue config;
    private final BlockingQueue<Claim> buffer;
    private final AtomicInteger processed = new AtomicInteger();
    private final AtomicInteger errors = new AtomicInteger();
    private ExecutorService workers;
    private volatile boolean running;

    public TransactionQueueEngine(QueueJobService jobs, TransactionProcessor processor, AppProperties props) {
        this.jobs = jobs;
        this.processor = processor;
        this.config = props.queue();
        this.buffer = new ArrayBlockingQueue<>(config.capacity());
    }

    @Override
    public void start() {
        if (!config.enabled()) return;
        running = true;
        AtomicInteger number = new AtomicInteger();
        workers = Executors.newFixedThreadPool(config.workers(),
                r -> new Thread(r, "tx-worker-" + number.incrementAndGet()));
        for (int i = 0; i < config.workers(); i++) workers.execute(this::consume);
    }

    /** Claims no more than the buffer can hold. Anything beyond that waits safely in MySQL. */
    @Scheduled(fixedDelayString = "${app.queue.poll-interval-ms}")
    public void dispatch() {
        int free = buffer.remainingCapacity();
        if (!running || free == 0) return;
        for (Claim claim : jobs.claim(free)) {
            if (!buffer.offer(claim)) jobs.release(claim);
        }
    }

    private void consume() {
        while (running) {
            try {
                Claim claim = buffer.poll(500, TimeUnit.MILLISECONDS);
                if (claim != null) handle(claim);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** A failure must never kill the worker thread. */
    void handle(Claim claim) {
        try {
            if (!jobs.start(claim)) return;
            processor.process(claim.jobId(), claim.token());
            processed.incrementAndGet();
        } catch (Exception e) {
            errors.incrementAndGet();
            log.warn("Job {} failed", claim.jobId(), e);
            try {
                jobs.fail(claim, e.getClass().getSimpleName());
            } catch (Exception again) {
                log.error("Could not record failure of job {}; lease recovery will retry it", claim.jobId(), again);
            }
        }
    }

    @Override
    public void stop() {
        running = false;
        if (workers == null) return;
        workers.shutdown();
        try {
            if (!workers.awaitTermination(30, TimeUnit.SECONDS)) workers.shutdownNow();
        } catch (InterruptedException e) {
            workers.shutdownNow();
            Thread.currentThread().interrupt();
        }
        List<Claim> waiting = new ArrayList<>();
        buffer.drainTo(waiting);
        waiting.forEach(jobs::release);
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    public Stats stats() {
        return new Stats(running, config.workers(), buffer.size(), config.capacity(), processed.get(), errors.get());
    }
}

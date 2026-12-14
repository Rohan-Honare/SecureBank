package com.securebank.queue;

/** What travels through the in-memory BlockingQueue: a job id and proof of the claim. */
public record Claim(Long jobId, String token) {}

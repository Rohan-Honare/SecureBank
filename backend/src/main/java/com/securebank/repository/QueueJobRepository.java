package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface QueueJobRepository extends JpaRepository<QueueJob, Long> {
    /** SKIP LOCKED lets several application instances claim different jobs without waiting. */
    @Query(value = """
        SELECT * FROM transaction_queue WHERE status = 'PENDING' AND available_at <= :now
        ORDER BY available_at, id LIMIT :limit FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<QueueJob> lockDue(@Param("now") Instant now, @Param("limit") int limit);

    @Query(value = """
        SELECT * FROM transaction_queue WHERE status IN ('CLAIMED','PROCESSING') AND lease_until < :now
        ORDER BY id LIMIT 100 FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<QueueJob> lockExpired(@Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from QueueJob j where j.id = :id")
    Optional<QueueJob> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from QueueJob j where j.transactionId = :txId")
    Optional<QueueJob> lockByTransactionId(@Param("txId") Long transactionId);

    long countByStatus(QueueStatus status);
}

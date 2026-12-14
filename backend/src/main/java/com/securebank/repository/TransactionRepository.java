package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface TransactionRepository extends JpaRepository<BankTransaction, Long>, JpaSpecificationExecutor<BankTransaction> {
    Optional<BankTransaction> findByReference(String reference);
    Optional<BankTransaction> findByInitiatorIdAndIdempotencyKey(Long initiatorId, String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from BankTransaction t where t.id = :id")
    Optional<BankTransaction> lockById(@Param("id") Long id);

    @Query("""
        select coalesce(sum(t.amount), 0) from BankTransaction t
        where t.initiatorId = :user and t.type = com.securebank.entity.TransactionType.TRANSFER
          and t.status = com.securebank.entity.TransactionStatus.SUCCESS and t.executedAt >= :since""")
    BigDecimal sentSince(@Param("user") Long userId, @Param("since") Instant since);

    @Query("""
        select count(t) from BankTransaction t
        where t.initiatorId = :user and t.type = com.securebank.entity.TransactionType.TRANSFER
          and t.createdAt > :since and t.createdAt <= :until""")
    long countTransfers(@Param("user") Long userId, @Param("since") Instant since, @Param("until") Instant until);

    @Query("""
        select count(t) from BankTransaction t
        where t.initiatorId = :user and t.status = com.securebank.entity.TransactionStatus.FAILED
          and t.updatedAt > :since""")
    long countFailed(@Param("user") Long userId, @Param("since") Instant since);
}

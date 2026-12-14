package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long>, JpaSpecificationExecutor<FraudAlert> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from FraudAlert a where a.id = :id")
    Optional<FraudAlert> lockById(@Param("id") Long id);

    @Query("select a.transactionId from FraudAlert a where a.id = :id")
    Optional<Long> transactionIdOf(@Param("id") Long id);

    boolean existsByTransactionId(Long transactionId);
}

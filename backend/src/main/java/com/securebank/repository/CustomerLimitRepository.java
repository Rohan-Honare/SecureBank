package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface CustomerLimitRepository extends JpaRepository<CustomerLimit, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerLimit c where c.userId = :userId")
    Optional<CustomerLimit> lockByUserId(@Param("userId") Long userId);
}

package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {
    List<Beneficiary> findByUserIdAndStatusNotOrderByNickname(Long userId, BeneficiaryStatus status);
    Optional<Beneficiary> findByUserIdAndAccountId(Long userId, Long accountId);
    Optional<Beneficiary> findByIdAndUserId(Long id, Long userId);
}

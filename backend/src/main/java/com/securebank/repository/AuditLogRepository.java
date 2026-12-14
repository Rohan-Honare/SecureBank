package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    long countByUserIdAndActionAndCreatedAtAfter(Long userId, String action, Instant since);
    Page<AuditLog> findByActionContainingIgnoreCase(String action, Pageable pageable);
}

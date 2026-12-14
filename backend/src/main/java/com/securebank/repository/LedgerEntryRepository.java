package com.securebank.repository;

import com.securebank.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    @Query("""
        select l from LedgerEntry l where l.accountId = :account and l.createdAt >= :from and l.createdAt < :to
        order by l.createdAt desc, l.id desc""")
    List<LedgerEntry> statement(@Param("account") Long accountId, @Param("from") Instant from, @Param("to") Instant to);
}

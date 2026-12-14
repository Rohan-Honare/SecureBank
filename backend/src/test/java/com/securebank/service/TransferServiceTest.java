package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.BankingDtos.TransferRequest;
import com.securebank.entity.*;
import com.securebank.exception.*;
import com.securebank.fraud.FraudDetectionService;
import com.securebank.fraud.FraudRuleEngine;
import com.securebank.queue.QueueJobService;
import com.securebank.repository.*;
import com.securebank.util.References;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {
    @Mock TransactionRepository transactions;
    @Mock BankAccountRepository accounts;
    @Mock BeneficiaryRepository beneficiaries;
    @Mock QueueJobRepository jobs;
    @Mock FraudAlertRepository alerts;
    @Mock UserRepository users;
    @Mock QueueJobService queue;
    @Mock FraudDetectionService fraud;
    @Mock TransactionQueryService queries;
    @Mock PasswordEncoder encoder;
    @Mock AuditService audit;
    @Mock PlatformTransactionManager manager;

    private TransferService service;
    private final TransferRequest request = new TransferRequest(1L, 2L, new BigDecimal("100.00"), null);

    @BeforeEach
    void setUp() {
        service = new TransferService(transactions, accounts, beneficiaries, jobs, alerts, users, queue, fraud,
                queries, encoder, audit, manager, Clock.systemUTC());
    }

    @Test
    void idempotencyKeyIsRequired() {
        assertThrows(InvalidTransactionException.class, () -> service.submit(5L, " ", request));
    }

    @Test
    void sameKeySameBodyReturnsTheOriginal() {
        BankTransaction existing = new BankTransaction();
        existing.setRequestHash(References.sha256("1|2|100|"));
        when(transactions.findByInitiatorIdAndIdempotencyKey(5L, "k")).thenReturn(Optional.of(existing));

        service.submit(5L, "k", request);

        verify(queries).view(5L, existing);
        verify(transactions, never()).saveAndFlush(any());
    }

    @Test
    void sameKeyDifferentBodyIsADuplicate() {
        BankTransaction existing = new BankTransaction();
        existing.setRequestHash("something else");
        when(transactions.findByInitiatorIdAndIdempotencyKey(5L, "k")).thenReturn(Optional.of(existing));
        assertThrows(DuplicateTransactionException.class, () -> service.submit(5L, "k", request));
    }

    @Test
    void insufficientBalanceIsRejectedAndAudited() {
        BankAccount source = account(1L, 5L);
        BankAccount destination = account(3L, 6L);
        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setAccountId(3L);
        beneficiary.setStatus(BeneficiaryStatus.VERIFIED);
        when(transactions.findByInitiatorIdAndIdempotencyKey(5L, "k")).thenReturn(Optional.empty());
        when(accounts.findById(1L)).thenReturn(Optional.of(source));
        when(accounts.findById(3L)).thenReturn(Optional.of(destination));
        when(beneficiaries.findByIdAndUserId(2L, 5L)).thenReturn(Optional.of(beneficiary));
        when(fraud.hardViolation(any())).thenReturn(Optional.of(
                new FraudRuleEngine.Violation("INSUFFICIENT_BALANCE", "Insufficient balance")));

        assertThrows(InsufficientBalanceException.class, () -> service.submit(5L, "k", request));

        verify(audit).recordFailure(eq(5L), eq("TRANSFER_REJECTED"), eq("TRANSFER_REQUEST"), any(Map.class));
        verify(jobs, never()).save(any());
    }

    private static BankAccount account(Long id, Long owner) {
        BankAccount a = new BankAccount();
        a.setId(id);
        a.setUserId(owner);
        return a;
    }
}

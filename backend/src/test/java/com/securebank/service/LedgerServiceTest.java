package com.securebank.service;

import com.securebank.entity.BankAccount;
import com.securebank.exception.InsufficientBalanceException;
import com.securebank.repository.LedgerEntryRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LedgerServiceTest {
    private final LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
    private final LedgerService ledger = new LedgerService(entries);

    @Test
    void debitNeverMakesBalanceNegative() {
        BankAccount account = new BankAccount();
        account.setBalance(new BigDecimal("10.00"));
        assertThrows(InsufficientBalanceException.class,
                () -> ledger.debit(account, new BigDecimal("10.01"), 1L));
        assertEquals(new BigDecimal("10.00"), account.getBalance());
        verifyNoInteractions(entries);
    }

    @Test
    void debitAndCreditPostEntries() {
        BankAccount account = new BankAccount();
        account.setBalance(new BigDecimal("10.00"));
        ledger.debit(account, new BigDecimal("4.00"), 1L);
        ledger.credit(account, new BigDecimal("1.50"), 2L);
        assertEquals(new BigDecimal("7.50"), account.getBalance());
        verify(entries, times(2)).save(any());
    }
}

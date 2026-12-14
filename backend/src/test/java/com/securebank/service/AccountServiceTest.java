package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.entity.*;
import com.securebank.exception.AccountNotFoundException;
import com.securebank.exception.InvalidTransactionException;
import com.securebank.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock BankAccountRepository accounts;
    @Mock LedgerEntryRepository ledger;
    @Mock TransactionRepository transactions;
    @Mock AuditService audit;
    @Mock Clock clock;
    @InjectMocks AccountService service;

    @Test
    void newAccountStartsEmptyAndActive() {
        var view = service.open(1L, AccountType.SAVINGS);
        assertEquals(BigDecimal.ZERO, view.balance());
        assertEquals(AccountStatus.ACTIVE, view.status());
        assertEquals(12, view.accountNumber().length());
        verify(accounts).save(any(BankAccount.class));
    }

    @Test
    void accountCountIsLimited() {
        when(accounts.countByUserIdAndStatusNot(1L, AccountStatus.CLOSED)).thenReturn(5L);
        assertThrows(InvalidTransactionException.class, () -> service.open(1L, AccountType.SAVINGS));
    }

    @Test
    void anotherCustomersAccountLooksMissing() {
        BankAccount account = new BankAccount();
        account.setUserId(2L);
        when(accounts.findById(9L)).thenReturn(Optional.of(account));
        assertThrows(AccountNotFoundException.class, () -> service.owned(1L, 9L));
    }
}

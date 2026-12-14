package com.securebank.service;

import com.securebank.entity.*;
import com.securebank.exception.InsufficientBalanceException;
import com.securebank.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * The only code that changes a balance. MANDATORY: it refuses to run outside a transaction,
 * and callers must already hold the row lock on the account.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class LedgerService {
    private final LedgerEntryRepository ledger;

    public LedgerService(LedgerEntryRepository ledger) {
        this.ledger = ledger;
    }

    public void debit(BankAccount account, BigDecimal amount, Long transactionId) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }
        post(account, Direction.DEBIT, amount, account.getBalance().subtract(amount), transactionId);
    }

    public void credit(BankAccount account, BigDecimal amount, Long transactionId) {
        post(account, Direction.CREDIT, amount, account.getBalance().add(amount), transactionId);
    }

    private void post(BankAccount account, Direction direction, BigDecimal amount, BigDecimal newBalance,
                      Long transactionId) {
        account.setBalance(newBalance);
        LedgerEntry entry = new LedgerEntry();
        entry.setTransactionId(transactionId);
        entry.setAccountId(account.getId());
        entry.setDirection(direction);
        entry.setAmount(amount);
        entry.setBalanceAfter(newBalance);
        ledger.save(entry);
    }
}

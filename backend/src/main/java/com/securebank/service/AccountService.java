package com.securebank.service;

import com.securebank.audit.AuditService;
import com.securebank.dto.BankingDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.AccountNotFoundException;
import com.securebank.exception.InvalidTransactionException;
import com.securebank.repository.*;
import com.securebank.util.BusinessTime;
import com.securebank.util.CsvWriter;
import com.securebank.util.References;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class AccountService {
    static final int MAX_OPEN_ACCOUNTS = 5;

    private final BankAccountRepository accounts;
    private final LedgerEntryRepository ledger;
    private final TransactionRepository transactions;
    private final AuditService audit;
    private final Clock clock;

    public AccountService(BankAccountRepository accounts, LedgerEntryRepository ledger,
                          TransactionRepository transactions, AuditService audit, Clock clock) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.transactions = transactions;
        this.audit = audit;
        this.clock = clock;
    }

    public AccountView open(Long userId, AccountType type) {
        if (accounts.countByUserIdAndStatusNot(userId, AccountStatus.CLOSED) >= MAX_OPEN_ACCOUNTS) {
            throw new InvalidTransactionException("You can hold at most " + MAX_OPEN_ACCOUNTS + " accounts");
        }
        BankAccount account = new BankAccount();
        String number;
        do {
            number = References.accountNumber();
        } while (accounts.existsByAccountNumber(number));
        account.setAccountNumber(number);
        account.setUserId(userId);
        account.setType(type);
        accounts.save(account);
        audit.record(userId, "ACCOUNT_CREATED", "ACCOUNT", account.getId(), Map.of("type", type.name()));
        return view(account, null);
    }

    @Transactional(readOnly = true)
    public List<AccountView> list(Long userId) {
        return accounts.findByUserIdOrderById(userId).stream().map(a -> view(a, null)).toList();
    }

    /** Ownership check. Another customer's account looks exactly like a missing one. */
    @Transactional(readOnly = true)
    public BankAccount owned(Long userId, Long accountId) {
        return accounts.findById(accountId)
                .filter(a -> a.getUserId().equals(userId))
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
    }

    @Transactional(readOnly = true)
    public List<StatementLine> statement(Long userId, Long accountId, LocalDate from, LocalDate to) {
        owned(userId, accountId);
        LocalDate end = to != null ? to : LocalDate.now(clock.withZone(BusinessTime.ZONE));
        LocalDate start = from != null ? from : end.minusDays(90);
        var entries = ledger.statement(accountId, BusinessTime.startOf(start), BusinessTime.startOf(end.plusDays(1)));
        var byId = transactions.findAllById(entries.stream().map(LedgerEntry::getTransactionId).toList())
                .stream().collect(Collectors.toMap(BankTransaction::getId, Function.identity()));
        return entries.stream().map(e -> {
            BankTransaction t = byId.get(e.getTransactionId());
            return new StatementLine(t.getReference(), t.getDescription(), e.getDirection(), e.getAmount(),
                    e.getBalanceAfter(), e.getCreatedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public String statementCsv(Long userId, Long accountId, LocalDate from, LocalDate to) {
        var rows = statement(userId, accountId, from, to).stream()
                .map(l -> java.util.Arrays.<Object>asList(l.at(), l.reference(), l.description(), l.direction(),
                        l.amount(), l.balanceAfter()))
                .toList();
        return CsvWriter.write(List.of("Date (UTC)", "Reference", "Description", "Type", "Amount", "Balance"), rows);
    }

    public static AccountView view(BankAccount a, String ownerName) {
        return new AccountView(a.getId(), a.getAccountNumber(), a.getType(), a.getBalance(), a.getStatus(),
                a.getCreatedAt(), ownerName);
    }
}

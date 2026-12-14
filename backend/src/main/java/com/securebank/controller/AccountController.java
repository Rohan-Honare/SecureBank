package com.securebank.controller;

import com.securebank.dto.BankingDtos.*;
import com.securebank.security.UserPrincipal;
import com.securebank.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public List<AccountView> list(@AuthenticationPrincipal UserPrincipal me) {
        return accounts.list(me.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView open(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody OpenAccount request) {
        return accounts.open(me.id(), request.type());
    }

    @GetMapping("/{id}")
    public AccountView get(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) {
        return AccountService.view(accounts.owned(me.id(), id), null);
    }

    @GetMapping("/{id}/statement")
    public List<StatementLine> statement(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        return accounts.statement(me.id(), id, from, to);
    }

    @GetMapping("/{id}/statement.csv")
    public ResponseEntity<String> statementCsv(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                               @RequestParam(required = false) LocalDate from,
                                               @RequestParam(required = false) LocalDate to) {
        return Downloads.csv("statement.csv", accounts.statementCsv(me.id(), id, from, to));
    }
}

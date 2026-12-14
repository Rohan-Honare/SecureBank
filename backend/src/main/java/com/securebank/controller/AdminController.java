package com.securebank.controller;

import com.securebank.dto.AdminDtos.*;
import com.securebank.dto.AuthDtos.UserView;
import com.securebank.dto.BankingDtos.*;
import com.securebank.dto.PageResponse;
import com.securebank.entity.QueueStatus;
import com.securebank.entity.TransactionStatus;
import com.securebank.entity.TransactionType;
import com.securebank.queue.TransactionQueueEngine;
import com.securebank.repository.QueueJobRepository;
import com.securebank.security.UserPrincipal;
import com.securebank.service.AdminService;
import com.securebank.service.SettingsService;
import com.securebank.service.TransactionQueryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final TransactionQueryService queries;
    private final SettingsService settings;
    private final TransactionQueueEngine engine;
    private final QueueJobRepository jobs;

    public AdminController(AdminService admin, TransactionQueryService queries, SettingsService settings,
                           TransactionQueueEngine engine, QueueJobRepository jobs) {
        this.admin = admin;
        this.queries = queries;
        this.settings = settings;
        this.engine = engine;
        this.jobs = jobs;
    }

    @GetMapping("/users")
    public PageResponse<UserView> users(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "10") int size) {
        return admin.users(page, size);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView createStaff(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody CreateStaff request) {
        return admin.createStaff(me.id(), request);
    }

    @PatchMapping("/users/{id}/status")
    public UserView setActive(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                              @Valid @RequestBody ActiveChange request) {
        return admin.setActive(me.id(), id, request.active());
    }

    @PutMapping("/users/{id}/roles")
    public UserView setRole(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                            @Valid @RequestBody RoleChange request) {
        return admin.changeRole(me.id(), id, request.role());
    }

    @PutMapping("/users/{id}/daily-limit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setLimit(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                         @Valid @RequestBody LimitChange request) {
        admin.setDailyLimit(me.id(), id, request.dailyLimit());
    }

    @GetMapping("/accounts")
    public PageResponse<AccountView> accounts(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return admin.accounts(page, size);
    }

    @PatchMapping("/accounts/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accountStatus(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                              @Valid @RequestBody AccountStatusChange request) {
        admin.setAccountStatus(me.id(), id, request.status());
    }

    @PostMapping("/accounts/{id}/deposits")
    public TransactionView deposit(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                   @Valid @RequestBody TellerRequest request) {
        return admin.teller(me.id(), key, id, TransactionType.DEPOSIT, request);
    }

    @PostMapping("/accounts/{id}/withdrawals")
    public TransactionView withdraw(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                    @Valid @RequestBody TellerRequest request) {
        return admin.teller(me.id(), key, id, TransactionType.WITHDRAWAL, request);
    }

    @GetMapping("/transactions")
    public PageResponse<TransactionView> transactions(@RequestParam(required = false) String q,
                                                      @RequestParam(required = false) TransactionType type,
                                                      @RequestParam(required = false) TransactionStatus status,
                                                      @RequestParam(required = false) LocalDate from,
                                                      @RequestParam(required = false) LocalDate to,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "10") int size,
                                                      @RequestParam(required = false) String sort) {
        return queries.search(null, new TransactionQueryService.Filter(q, type, status, from, to), page, size, sort);
    }

    @GetMapping("/fraud-rules")
    public List<RuleView> rules() {
        return admin.rules();
    }

    @PutMapping("/fraud-rules/{id}")
    public RuleView updateRule(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                               @Valid @RequestBody RuleUpdate request) {
        return admin.updateRule(me.id(), id, request);
    }

    @GetMapping("/settings")
    public SettingsService.Risk settings() {
        return settings.risk();
    }

    @PutMapping("/settings")
    public SettingsService.Risk updateSettings(@AuthenticationPrincipal UserPrincipal me,
                                               @Valid @RequestBody Settings request) {
        admin.updateSettings(me.id(), request);
        return settings.risk();
    }

    @GetMapping("/audit-logs")
    public PageResponse<AuditView> audit(@RequestParam(required = false) String action,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "15") int size) {
        return admin.auditLogs(action, page, size);
    }

    @PostMapping("/announcements")
    public Map<String, Integer> announce(@AuthenticationPrincipal UserPrincipal me,
                                         @Valid @RequestBody Announcement request) {
        return Map.of("recipients", admin.announce(me.id(), request));
    }

    @GetMapping("/system/queue")
    public Map<String, Object> queue() {
        Map<QueueStatus, Long> counts = new EnumMap<>(QueueStatus.class);
        for (QueueStatus s : QueueStatus.values()) counts.put(s, jobs.countByStatus(s));
        return Map.of("engine", engine.stats(), "jobs", counts);
    }
}

package com.securebank.controller;

import com.securebank.dto.BankingDtos.TransactionView;
import com.securebank.dto.PageResponse;
import com.securebank.entity.TransactionStatus;
import com.securebank.entity.TransactionType;
import com.securebank.security.UserPrincipal;
import com.securebank.service.TransactionQueryService;
import com.securebank.service.TransactionQueryService.Filter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
    private final TransactionQueryService queries;

    public TransactionController(TransactionQueryService queries) {
        this.queries = queries;
    }

    @GetMapping
    public PageResponse<TransactionView> list(@AuthenticationPrincipal UserPrincipal me,
                                              @RequestParam(required = false) String q,
                                              @RequestParam(required = false) TransactionType type,
                                              @RequestParam(required = false) TransactionStatus status,
                                              @RequestParam(required = false) LocalDate from,
                                              @RequestParam(required = false) LocalDate to,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestParam(required = false) String sort) {
        return queries.search(me.id(), new Filter(q, type, status, from, to), page, size, sort);
    }

    @GetMapping("/export.csv")
    public ResponseEntity<String> export(@AuthenticationPrincipal UserPrincipal me,
                                         @RequestParam(required = false) String q,
                                         @RequestParam(required = false) TransactionType type,
                                         @RequestParam(required = false) TransactionStatus status,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        return Downloads.csv("transactions.csv", queries.csv(me.id(), new Filter(q, type, status, from, to)));
    }

    @GetMapping("/{reference}")
    public TransactionView one(@AuthenticationPrincipal UserPrincipal me, @PathVariable String reference) {
        return queries.byReference(me.id(), reference);
    }
}

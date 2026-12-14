package com.securebank.controller;

import com.securebank.dto.BankingDtos.*;
import com.securebank.security.UserPrincipal;
import com.securebank.service.TransactionQueryService;
import com.securebank.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {
    private final TransferService transfers;
    private final TransactionQueryService queries;

    public TransferController(TransferService transfers, TransactionQueryService queries) {
        this.transfers = transfers;
        this.queries = queries;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TransactionView submit(@AuthenticationPrincipal UserPrincipal me,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                  @Valid @RequestBody TransferRequest request) {
        return transfers.submit(me.id(), key, request);
    }

    @GetMapping("/{reference}")
    public TransactionView status(@AuthenticationPrincipal UserPrincipal me, @PathVariable String reference) {
        return queries.byReference(me.id(), reference);
    }

    @PostMapping("/{reference}/verify")
    public TransactionView verify(@AuthenticationPrincipal UserPrincipal me, @PathVariable String reference,
                                  @Valid @RequestBody PasswordConfirm request) {
        return transfers.verify(me.id(), reference, request.password());
    }
}

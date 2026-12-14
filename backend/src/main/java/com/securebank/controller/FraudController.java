package com.securebank.controller;

import com.securebank.dto.FraudDtos.*;
import com.securebank.dto.PageResponse;
import com.securebank.entity.AlertStatus;
import com.securebank.entity.RiskLevel;
import com.securebank.fraud.FraudAlertService;
import com.securebank.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fraud/alerts")
public class FraudController {
    private final FraudAlertService alerts;

    public FraudController(FraudAlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    public PageResponse<AlertSummary> list(@RequestParam(required = false) AlertStatus status,
                                           @RequestParam(required = false) RiskLevel level,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return alerts.search(status, level, page, size);
    }

    @GetMapping("/{id}")
    public AlertDetail detail(@PathVariable Long id) {
        return alerts.detail(id);
    }

    @PatchMapping("/{id}/status")
    public AlertDetail status(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                              @Valid @RequestBody StatusChange request) {
        alerts.changeStatus(me.id(), id, request.status(), request.note());
        return alerts.detail(id);
    }

    @PostMapping("/{id}/notes")
    public AlertDetail note(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                            @Valid @RequestBody Note request) {
        alerts.addNote(me.id(), id, request.note());
        return alerts.detail(id);
    }

    @PostMapping("/{id}/approve")
    public AlertDetail approve(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                               @Valid @RequestBody Decision request) {
        alerts.approve(me.id(), id, request.note());
        return alerts.detail(id);
    }

    @PostMapping("/{id}/reject")
    public AlertDetail reject(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                              @Valid @RequestBody Decision request) {
        alerts.reject(me.id(), id, request.note());
        return alerts.detail(id);
    }
}

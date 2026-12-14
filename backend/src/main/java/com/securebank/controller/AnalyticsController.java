package com.securebank.controller;

import com.securebank.analytics.AnalyticsService;
import com.securebank.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/customer/overview")
    public Map<String, Object> customer(@AuthenticationPrincipal UserPrincipal me,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return analytics.customerOverview(me.id(), from, to);
    }

    @GetMapping("/customer/transactions")
    public List<Map<String, Object>> customerTransactions(@AuthenticationPrincipal UserPrincipal me,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return analytics.customerTransactions(me.id(), from, to);
    }

    @GetMapping("/admin/overview")
    public Map<String, Object> admin(@RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to) {
        return analytics.adminOverview(from, to);
    }

    @GetMapping("/transactions/daily")
    public List<Map<String, Object>> daily(@RequestParam(required = false) LocalDate from,
                                           @RequestParam(required = false) LocalDate to) {
        return analytics.daily(from, to);
    }

    @GetMapping("/transactions/monthly")
    public List<Map<String, Object>> monthly(@RequestParam(required = false) LocalDate from,
                                             @RequestParam(required = false) LocalDate to) {
        return analytics.monthly(from, to);
    }

    @GetMapping("/transactions/status")
    public List<Map<String, Object>> status(@RequestParam(required = false) LocalDate from,
                                            @RequestParam(required = false) LocalDate to) {
        return analytics.statusDistribution(from, to);
    }

    @GetMapping("/transactions/cash-flow")
    public List<Map<String, Object>> cashFlow(@RequestParam(required = false) LocalDate from,
                                              @RequestParam(required = false) LocalDate to) {
        return analytics.cashFlow(from, to);
    }

    @GetMapping("/transactions/customers")
    public List<Map<String, Object>> customers(@RequestParam(required = false) LocalDate from,
                                               @RequestParam(required = false) LocalDate to) {
        return analytics.customerActivity(from, to);
    }

    @GetMapping("/fraud/overview")
    public Map<String, Object> fraud(@RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to) {
        return analytics.fraudOverview(from, to);
    }

    @GetMapping("/fraud/trends")
    public Map<String, Object> trends(@RequestParam(required = false) LocalDate from,
                                      @RequestParam(required = false) LocalDate to) {
        return analytics.fraudTrends(from, to);
    }

    @GetMapping("/fraud/risk-distribution")
    public List<Map<String, Object>> risk(@RequestParam(required = false) LocalDate from,
                                          @RequestParam(required = false) LocalDate to) {
        return analytics.riskDistribution(from, to);
    }
}

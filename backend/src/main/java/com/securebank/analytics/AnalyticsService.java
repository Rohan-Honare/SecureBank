package com.securebank.analytics;

import com.securebank.util.BusinessTime;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

/** All figures are aggregated in MySQL; the browser only draws them. */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {
    private static final String LOCAL = "CONVERT_TZ(t.created_at,'+00:00','" + BusinessTime.SQL_OFFSET + "')";
    private static final String DAY = "DATE_FORMAT(" + LOCAL + ",'%Y-%m-%d')";
    private static final String MONTH = "DATE_FORMAT(" + LOCAL + ",'%Y-%m')";
    private static final String RANGE = " t.created_at >= :from AND t.created_at < :to ";

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public AnalyticsService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private Map<String, Object> params(LocalDate from, LocalDate to, int defaultDays) {
        LocalDate end = to != null ? to : LocalDate.now(clock.withZone(BusinessTime.ZONE));
        LocalDate start = from != null ? from : end.minusDays(defaultDays - 1L);
        Map<String, Object> p = new HashMap<>();
        p.put("from", Timestamp.from(BusinessTime.startOf(start)));
        p.put("to", Timestamp.from(BusinessTime.startOf(end.plusDays(1))));
        return p;
    }

    private List<Map<String, Object>> rows(String sql, Map<String, Object> p) {
        return jdbc.queryForList(sql, p);
    }

    public Map<String, Object> customerOverview(Long userId, LocalDate from, LocalDate to) {
        var p = params(from, to, 30);
        p.put("user", userId);
        p.put("month", Timestamp.from(BusinessTime.startOf(
                LocalDate.now(clock.withZone(BusinessTime.ZONE)).withDayOfMonth(1))));
        return jdbc.queryForMap("""
            SELECT
              (SELECT COALESCE(SUM(balance),0) FROM bank_accounts WHERE user_id = :user) AS totalBalance,
              (SELECT COALESCE(SUM(t.amount),0) FROM transactions t
                 JOIN bank_accounts s ON s.id = t.source_id LEFT JOIN bank_accounts d ON d.id = t.destination_id
                WHERE s.user_id = :user AND (d.user_id IS NULL OR d.user_id <> :user)
                  AND t.status = 'SUCCESS' AND t.created_at >= :from AND t.created_at < :to) AS totalSent,
              (SELECT COALESCE(SUM(t.amount),0) FROM transactions t
                 JOIN bank_accounts d ON d.id = t.destination_id LEFT JOIN bank_accounts s ON s.id = t.source_id
                WHERE d.user_id = :user AND (s.user_id IS NULL OR s.user_id <> :user)
                  AND t.status = 'SUCCESS' AND t.created_at >= :from AND t.created_at < :to) AS totalReceived,
              (SELECT COUNT(*) FROM transactions t
                 LEFT JOIN bank_accounts s ON s.id = t.source_id LEFT JOIN bank_accounts d ON d.id = t.destination_id
                WHERE (s.user_id = :user OR (d.user_id = :user AND t.status = 'SUCCESS'))
                  AND t.created_at >= :month) AS monthlyCount
            """, p);
    }

    public List<Map<String, Object>> customerTransactions(Long userId, LocalDate from, LocalDate to) {
        var p = params(from, to, 30);
        p.put("user", userId);
        return rows("SELECT " + DAY + " AS date, " + """
                SUM(IF(s.user_id = :user AND (d.user_id IS NULL OR d.user_id <> :user), t.amount, 0)) AS sent,
                SUM(IF(d.user_id = :user AND (s.user_id IS NULL OR s.user_id <> :user), t.amount, 0)) AS received,
                COUNT(*) AS count
                FROM transactions t
                LEFT JOIN bank_accounts s ON s.id = t.source_id LEFT JOIN bank_accounts d ON d.id = t.destination_id
                WHERE (s.user_id = :user OR d.user_id = :user) AND t.status = 'SUCCESS' AND
                """ + RANGE + "GROUP BY date ORDER BY date", p);
    }

    public Map<String, Object> adminOverview(LocalDate from, LocalDate to) {
        var p = params(from, to, 30);
        return jdbc.queryForMap("""
            SELECT
              (SELECT COUNT(*) FROM users u JOIN user_roles ur ON ur.user_id = u.id
                 JOIN roles r ON r.id = ur.role_id WHERE r.name = 'CUSTOMER') AS totalCustomers,
              (SELECT COUNT(*) FROM bank_accounts) AS totalAccounts,
              (SELECT COUNT(*) FROM bank_accounts WHERE status = 'ACTIVE') AS activeAccounts,
              (SELECT COUNT(*) FROM bank_accounts WHERE status = 'BLOCKED') AS blockedAccounts,
              COALESCE(SUM(IF(t.status = 'SUCCESS', t.amount, 0)),0) AS transactionVolume,
              COALESCE(SUM(t.status = 'SUCCESS'),0) AS successfulTransactions,
              COALESCE(SUM(t.status = 'FAILED'),0) AS failedTransactions,
              COALESCE(SUM(t.status IN ('PENDING','PROCESSING')),0) AS pendingTransactions,
              COALESCE(SUM(t.status = 'FLAGGED'),0) AS flaggedTransactions,
              COALESCE(SUM(IF(t.status = 'SUCCESS' AND t.type = 'DEPOSIT', t.amount, 0)),0) AS totalDeposits,
              COALESCE(SUM(IF(t.status = 'SUCCESS' AND t.type = 'WITHDRAWAL', t.amount, 0)),0) AS totalWithdrawals
            FROM transactions t WHERE""" + RANGE, p);
    }

    public List<Map<String, Object>> daily(LocalDate from, LocalDate to) {
        return rows("SELECT " + DAY + " AS date, COUNT(*) AS count, "
                + "SUM(IF(t.status='SUCCESS', t.amount, 0)) AS amount FROM transactions t WHERE" + RANGE
                + "GROUP BY date ORDER BY date", params(from, to, 30));
    }

    public List<Map<String, Object>> monthly(LocalDate from, LocalDate to) {
        return rows("SELECT " + MONTH + " AS month, COUNT(*) AS count, "
                + "SUM(IF(t.status='SUCCESS', t.amount, 0)) AS amount FROM transactions t WHERE" + RANGE
                + "GROUP BY month ORDER BY month", params(from, to, 365));
    }

    public List<Map<String, Object>> statusDistribution(LocalDate from, LocalDate to) {
        return rows("SELECT t.status AS name, COUNT(*) AS value FROM transactions t WHERE" + RANGE
                + "GROUP BY t.status", params(from, to, 30));
    }

    public List<Map<String, Object>> cashFlow(LocalDate from, LocalDate to) {
        return rows("SELECT " + MONTH + " AS month, "
                + "SUM(IF(t.type='DEPOSIT', t.amount, 0)) AS deposits, "
                + "SUM(IF(t.type='WITHDRAWAL', t.amount, 0)) AS withdrawals "
                + "FROM transactions t WHERE t.status='SUCCESS' AND t.type <> 'TRANSFER' AND" + RANGE
                + "GROUP BY month ORDER BY month", params(from, to, 365));
    }

    public List<Map<String, Object>> customerActivity(LocalDate from, LocalDate to) {
        return rows("SELECT u.full_name AS name, COUNT(*) AS count, SUM(t.amount) AS amount "
                + "FROM transactions t JOIN users u ON u.id = t.initiator_id "
                + "WHERE t.type='TRANSFER' AND" + RANGE
                + "GROUP BY u.id, u.full_name ORDER BY count DESC, amount DESC LIMIT 10", params(from, to, 30));
    }

    public Map<String, Object> fraudOverview(LocalDate from, LocalDate to) {
        return jdbc.queryForMap("""
            SELECT
              (SELECT COUNT(*) FROM fraud_alerts t WHERE t.created_at >= :from AND t.created_at < :to) AS totalAlerts,
              (SELECT COUNT(*) FROM fraud_alerts WHERE status IN ('NEW','UNDER_REVIEW','ESCALATED')) AS pendingInvestigations,
              COALESCE(SUM(t.risk_level = 'HIGH'),0) AS highRisk,
              COALESCE(SUM(t.risk_level = 'MEDIUM'),0) AS mediumRisk,
              COALESCE(SUM(t.risk_level = 'LOW'),0) AS lowRisk
            FROM transactions t WHERE""" + RANGE, params(from, to, 30));
    }

    public Map<String, Object> fraudTrends(LocalDate from, LocalDate to) {
        var p = params(from, to, 365);
        var monthly = rows("SELECT " + MONTH + " AS month, COUNT(*) AS alerts, "
                + "SUM(t.status='APPROVED') AS approved, SUM(t.status='REJECTED') AS rejected "
                + "FROM fraud_alerts t WHERE" + RANGE + "GROUP BY month ORDER BY month", p);
        var byRule = rows("SELECT r.name AS name, COUNT(*) AS value FROM fraud_rule_hits t "
                + "JOIN fraud_rules r ON r.id = t.rule_id WHERE" + RANGE + "GROUP BY r.id, r.name ORDER BY value DESC", p);
        return Map.of("monthly", monthly, "rules", byRule);
    }

    public List<Map<String, Object>> riskDistribution(LocalDate from, LocalDate to) {
        return rows("SELECT t.risk_level AS name, COUNT(*) AS value FROM transactions t "
                + "WHERE t.risk_level IS NOT NULL AND" + RANGE + "GROUP BY t.risk_level", params(from, to, 30));
    }
}

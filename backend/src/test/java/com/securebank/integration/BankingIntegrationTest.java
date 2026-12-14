package com.securebank.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securebank.dto.BankingDtos.*;
import com.securebank.entity.*;
import com.securebank.exception.ApiException;
import com.securebank.fraud.FraudAlertService;
import com.securebank.queue.Claim;
import com.securebank.queue.QueueJobService;
import com.securebank.service.*;
import com.securebank.transaction.TransactionProcessor;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Runs against a real MySQL so that row locks behave as in production.
 * WARNING: the database securebank_test is dropped and recreated.
 * Enable with TEST_DB_USERNAME and TEST_DB_PASSWORD.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DB_USERNAME", matches = ".+")
class BankingIntegrationTest {
    private static final String SERVER = "jdbc:mysql://localhost:3306/";
    private static final long ADMIN = 1L;
    private static final long ANALYST = 2L;
    private static final String PASSWORD = "Secret@123";
    private static final AtomicLong SEQUENCE = new AtomicLong(1);

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) throws Exception {
        String user = System.getenv("TEST_DB_USERNAME");
        String password = Objects.toString(System.getenv("TEST_DB_PASSWORD"), "");
        rebuild(user, password);
        registry.add("spring.datasource.url", () -> SERVER
                + "securebank_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("app.security.jwt.secret", () -> "integration-test-secret-0123456789abcdef");
        registry.add("app.security.auth-requests-per-minute", () -> 1000);
        registry.add("app.queue.enabled", () -> false);
    }

    private static void rebuild(String user, String password) throws SQLException, IOException {
        try (var connection = DriverManager.getConnection(SERVER, user, password);
             var statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS securebank_test");
            statement.execute("CREATE DATABASE securebank_test");
            statement.execute("USE securebank_test");
            for (String file : List.of("../database/schema.sql", "../database/sample-data.sql")) {
                StringBuilder sql = new StringBuilder();
                Files.readAllLines(Path.of(file)).stream()
                        .filter(l -> !l.startsWith("--") && !l.startsWith("USE ") && !l.startsWith("CREATE DATABASE"))
                        .forEach(l -> sql.append(l).append('\n'));
                for (String part : sql.toString().split(";\\s*\n")) {
                    if (!part.isBlank()) statement.execute(part);
                }
            }
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserService users;
    @Autowired AccountService accounts;
    @Autowired AdminService admin;
    @Autowired BeneficiaryService beneficiaries;
    @Autowired TransferService transfers;
    @Autowired TransactionQueryService queries;
    @Autowired FraudAlertService alerts;
    @Autowired QueueJobService queue;
    @Autowired TransactionProcessor processor;

    private record Pair(User sender, Long source, Long destination, Long beneficiary) {}

    private User customer() {
        long n = SEQUENCE.getAndIncrement();
        return users.create("it" + n + "@securebank.test", String.format("8%09d", n), "Test User " + n,
                PASSWORD, RoleName.CUSTOMER);
    }

    private Pair pair(String openingBalance) {
        User sender = customer();
        User receiver = customer();
        var from = accounts.open(sender.getId(), AccountType.SAVINGS);
        var to = accounts.open(receiver.getId(), AccountType.SAVINGS);
        admin.teller(ADMIN, UUID.randomUUID().toString(), from.id(), TransactionType.DEPOSIT,
                new TellerRequest(new BigDecimal(openingBalance), "seed"));
        var added = beneficiaries.add(sender.getId(),
                new AddBeneficiary(to.accountNumber(), receiver.getFullName(), "friend"));
        beneficiaries.verify(sender.getId(), added.id(), PASSWORD);
        return new Pair(sender, from.id(), to.id(), added.id());
    }

    private TransactionView send(Pair p, String amount, String key) {
        return transfers.submit(p.sender().getId(), key,
                new TransferRequest(p.source(), p.beneficiary(), new BigDecimal(amount), "test"));
    }

    private void run(Claim claim) {
        if (queue.start(claim)) processor.process(claim.jobId(), claim.token());
    }

    private void drain() {
        queue.claim(100).forEach(this::run);
    }

    private BigDecimal balance(Long account) {
        return jdbc.queryForObject("SELECT balance FROM bank_accounts WHERE id = ?", BigDecimal.class, account);
    }

    private TransactionStatus statusOf(Pair p, String reference) {
        return queries.byReference(p.sender().getId(), reference).status();
    }

    private Cookie login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("access_token");
    }

    @Test
    void authenticationAndRoles() throws Exception {
        String body = json.writeValueAsString(Map.of("email", "new@securebank.test", "phone", "7000000001",
                "fullName", "New User", "password", PASSWORD));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()); // no CSRF token
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(cookie().httpOnly("access_token", true));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'new@securebank.test'",
                String.class);
        assertTrue(hash.startsWith("$2"));

        Cookie session = login("new@securebank.test", PASSWORD);
        mvc.perform(get("/api/accounts").cookie(session)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/users").cookie(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    void ownershipIsEnforced() throws Exception {
        Pair p = pair("100");
        User stranger = customer();
        Cookie session = login(stranger.getEmail(), PASSWORD);
        mvc.perform(get("/api/accounts/" + p.source()).cookie(session)).andExpect(status().isNotFound());
        mvc.perform(get("/api/accounts/" + p.source() + "/statement").cookie(session)).andExpect(status().isNotFound());
    }

    @Test
    void transferMovesMoneyOnce() {
        Pair p = pair("1000");
        var first = send(p, "250", "same-key");
        var second = send(p, "250", "same-key");
        assertEquals(first.reference(), second.reference());
        assertThrows(ApiException.class, () -> send(p, "251", "same-key"));
        drain();
        drain();
        assertEquals(TransactionStatus.SUCCESS, statusOf(p, first.reference()));
        assertEquals(0, balance(p.source()).compareTo(new BigDecimal("750")));
        assertEquals(0, balance(p.destination()).compareTo(new BigDecimal("250")));
    }

    @Test
    void parallelTransfersNeverOverdraw() throws Exception {
        Pair p = pair("500");
        for (int i = 0; i < 9; i++) send(p, "100", "parallel-" + i);
        List<Claim> claims = queue.claim(100);
        assertEquals(9, claims.size());

        var pool = Executors.newFixedThreadPool(9);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (Claim c : claims) results.add(pool.submit(() -> run(c)));
            for (Future<?> f : results) f.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdown();
        }

        assertEquals(0, balance(p.source()).signum());
        assertEquals(0, balance(p.destination()).compareTo(new BigDecimal("500")));
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM transactions WHERE source_id = ? AND status = 'SUCCESS'",
                Integer.class, p.source()));
    }

    @Test
    void failedCreditRollsBackTheDebit() {
        Pair p = pair("1000");
        var view = send(p, "100", "rollback");
        // Make the credit overflow DECIMAL(19,2), so the database rejects it mid-transaction.
        jdbc.update("UPDATE bank_accounts SET balance = 99999999999999999.99 WHERE id = ?", p.destination());
        Claim claim = queue.claim(100).getFirst();
        assertTrue(queue.start(claim));
        assertThrows(RuntimeException.class, () -> processor.process(claim.jobId(), claim.token()));

        assertEquals(0, balance(p.source()).compareTo(new BigDecimal("1000")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ledger_entries WHERE account_id = ?",
                Integer.class, p.source())); // only the opening deposit
        queue.fail(claim, "test");
        assertEquals(TransactionStatus.PENDING, statusOf(p, view.reference()));
        jdbc.update("UPDATE bank_accounts SET balance = 0 WHERE id = ?", p.destination());
        jdbc.update("UPDATE transaction_queue SET available_at = '2000-01-01' WHERE id = ?", claim.jobId());
        drain();
        assertEquals(TransactionStatus.SUCCESS, statusOf(p, view.reference()));
    }

    @Test
    void suspiciousTransferWaitsForOneApproval() throws Exception {
        Pair p = pair("100000");
        var view = send(p, "60000", "large");
        drain();
        assertEquals(TransactionStatus.FLAGGED, statusOf(p, view.reference()));
        assertEquals(0, balance(p.source()).compareTo(new BigDecimal("100000")));
        Long alert = jdbc.queryForObject("SELECT a.id FROM fraud_alerts a JOIN transactions t ON t.id = a.transaction_id "
                + "WHERE t.reference = ?", Long.class, view.reference());

        mvc.perform(post("/api/fraud/alerts/" + alert + "/approve").with(csrf())
                        .cookie(login("admin@securebank.test", "Admin@123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        alerts.approve(ANALYST, alert, "confirmed");
        assertThrows(ApiException.class, () -> alerts.approve(ANALYST, alert, "again"));
        drain();
        assertEquals(TransactionStatus.SUCCESS, statusOf(p, view.reference()));
        assertEquals(0, balance(p.source()).compareTo(new BigDecimal("40000")));
    }

    @Test
    void expiredLeaseIsRecovered() {
        Pair p = pair("500");
        var view = send(p, "100", "recover");
        Claim lost = queue.claim(100).getFirst(); // the "crashed" worker
        jdbc.update("UPDATE transaction_queue SET lease_until = '2000-01-01' WHERE id = ?", lost.jobId());
        queue.recoverExpired();
        assertFalse(queue.start(lost));
        drain();
        assertEquals(TransactionStatus.SUCCESS, statusOf(p, view.reference()));
    }

    @Test
    void analyticsAndNotificationsUseRealRows() throws Exception {
        mvc.perform(get("/api/analytics/admin/overview").cookie(login("admin@securebank.test", "Admin@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCustomers").isNumber());
        mvc.perform(get("/api/analytics/fraud/trends").cookie(login("analyst@securebank.test", "Analyst@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rules").isArray());
        mvc.perform(get("/api/notifications").cookie(login("aarav@securebank.test", "Customer@123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isNotEmpty());
    }
}

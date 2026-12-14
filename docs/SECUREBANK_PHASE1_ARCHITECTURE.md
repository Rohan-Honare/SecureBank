# SecureBank: Phase 1, Planning and Architecture

**Banking Management and Intelligent Rule-Based Fraud Detection System**

## 0. Design decisions that fill gaps in the requirements

| # | Gap | Decision |
|---|-----|----------|
| 1 | Dashboards need deposit and withdrawal totals, but no feature creates them | Admin "teller" deposit and withdrawal APIs, audited, using the same ledger service as transfers |
| 2 | Statements need a running balance | Add a `ledger_entries` table (every money movement writes its debit and credit rows) |
| 3 | Some "fraud rules" must always block | **Hard rules** (account status, balance, per-transaction maximum, daily limit) fail the transfer. **Scored rules** produce the risk score |
| 4 | Rapid and unusual-frequency rules overlap | Rapid: 3 or more transfers in 5 minutes. Unusual frequency: 10 or more in 24 hours. Both configurable |
| 5 | A flagged transfer might reserve funds or not | No hold and no debit. Balance and limits are rechecked on approval, which can therefore fail |
| 6 | Spring Boot 3.x support | Use **3.5.16**, the last 3.x release. Its open-source support ended on 30 June 2026. That is fine for this project, but not for a real bank |
| 7 | Extra tables needed | `ledger_entries`, `customer_limits`, `fraud_rule_hits`, `system_settings`, `login_history` |

## 1. Project overview

SecureBank is a modular monolith. Customers hold accounts and send money to beneficiaries. Each transfer is stored durably, processed asynchronously by a Java worker pool, scored by configurable rules, and then completed, flagged for review, or failed. It is a demonstration system with fictional data and a single currency (INR).

## 2. Business requirements

- **BR1** Money is never created, lost or spent twice.
- **BR2** Every transfer is traceable from request to outcome.
- **BR3** Suspicious transfers are held for a human decision.
- **BR4** Fraud policy changes without a code change.
- **BR5** Each role sees and does only what it is authorised to.
- **BR6** An accepted transfer survives an application restart.

## 3. Functional requirements

| Area | Requirements |
|---|---|
| Auth | Register, login, logout, refresh, change password, profile, login history, activate or deactivate users |
| Accounts | Open multiple accounts, unique number, balance, statement, block, unblock, close |
| Beneficiaries | Add, edit, verify, soft delete, search, "new" indicator |
| Transfers | Submit with idempotency key, track status, history with search, filters, sorting, pagination, CSV |
| Fraud | Hard and scored rules, risk level, alerts, review, approve, reject, escalate, notes |
| Admin | Users and roles, accounts, teller operations, rules and thresholds, audit, announcements, queue health |
| Analytics | Customer, admin and fraud aggregates from MySQL with date filters |
| Notifications | Transfer outcome, fraud alert, beneficiary added, account status, announcements |

Account status rules: `ACTIVE` and `BLOCKED` are reversible. `CLOSED` is final and requires a zero balance.

## 4. Non-functional requirements

| Quality | Target |
|---|---|
| Integrity | Debit, credit, ledger, status and job completion commit in one database transaction |
| Concurrency | 100 parallel transfers from one account never produce a negative balance |
| Recovery | Unfinished jobs resume within one lease period (60 s) |
| Performance | Transfer submission under 500 ms and lists under 1 s on a local machine |
| Security | BCrypt (strength 12), HttpOnly cookies, CSRF protection, ownership checks, rate limits |
| Usability | Responsive from 360 px, keyboard accessible, dark and light themes |
| Maintainability | Layered code, DTOs, constructor injection, centralised errors |

## 5. System architecture

```mermaid
flowchart TB
    UI["React SPA (Vite)"] -->|"HTTPS, JSON, cookies"| SEC["Security filters: rate limit, JWT, CSRF"]
    SEC --> API["REST controllers"]
    API --> SVC["Services"]
    SVC --> REPO["Spring Data JPA repositories"]
    REPO --> DB[("MySQL 8: securebank_db")]
    SVC -->|"job saved in same transaction"| DB
    DISP["Queue dispatcher (scheduled)"] -->|"claim due jobs"| DB
    DISP -->|"job IDs"| BQ["ArrayBlockingQueue"]
    BQ --> POOL["Fixed worker pool"]
    POOL --> PROC["Transaction processor"]
    PROC --> FRAUD["Fraud rule engine"]
    PROC --> REPO
```

## 6. Backend architecture

| Layer | Responsibility | Rule |
|---|---|---|
| Controller | HTTP mapping, validation, DTOs | No business logic |
| Service | Business rules, transaction boundaries, ownership checks | Owns `@Transactional` |
| Repository | Queries, locks, aggregations | No rules |
| Entity | Table mapping, `@Version` | Never returned by APIs |

**Security model.** A 15-minute access JWT and a rotating 7-day refresh token are sent as HttpOnly, Secure, SameSite=Strict cookies. Only a hash of the refresh token is stored. Because cookies are sent automatically, CSRF protection stays **on** (`XSRF-TOKEN` cookie echoed in the `X-XSRF-TOKEN` header). The JWT filter checks that the user is still active and that `token_version` matches, so deactivation and password changes take effect immediately. In development the Vite proxy keeps both apps on one origin.

**Separation of duties.** Only a fraud analyst decides alerts. Admins can view them but cannot approve them. No role can edit a balance directly.

## 7. Frontend architecture

- **State:** `AuthContext` (user, roles), `ThemeContext`, `NotificationContext` (unread count, toasts). Page data lives in hooks.
- **Routing:** `ProtectedRoute` and `RoleRoute`, lazy-loaded pages per role, animated transitions, error boundary.
- **HTTP:** one Axios instance with `withCredentials`, CSRF header, and a single shared refresh on 401.
- **Live updates:** polling. Transfer status every 1.5 s until settled, analyst alerts every 10 s, notifications every 15 s. It is simpler than WebSocket and enough here.
- **Money:** amounts travel as strings and are only formatted in React, never calculated.

## 8. MySQL ER diagram

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    users ||--o{ bank_accounts : owns
    users ||--|| customer_limits : limited_by
    users ||--o{ beneficiaries : saves
    bank_accounts ||--o{ beneficiaries : targeted_by
    users ||--o{ transactions : initiates
    bank_accounts |o--o{ transactions : source
    bank_accounts |o--o{ transactions : destination
    transactions ||--o| transaction_queue : processed_by
    transactions ||--o{ ledger_entries : posts
    bank_accounts ||--o{ ledger_entries : records
    transactions ||--o{ fraud_rule_hits : triggers
    fraud_rules ||--o{ fraud_rule_hits : matched
    transactions ||--o| fraud_alerts : raises
    fraud_alerts ||--o{ fraud_investigations : history
    users ||--o{ fraud_investigations : performs
    users ||--o{ notifications : receives
    users |o--o{ audit_logs : acts
    users ||--o{ refresh_tokens : holds
    users |o--o{ login_history : attempts
```

`system_settings` stands alone.

## 9. Transaction processing workflow

```mermaid
flowchart TD
    A["POST /api/transfers with Idempotency-Key"] --> B{"Key already used?"}
    B -->|"same body"| C["Return original transaction"]
    B -->|"different body"| D["409 Conflict"]
    B -->|"no"| E{"Ownership, beneficiary, status, amount, balance valid?"}
    E -->|"no"| F["4xx error, audit, count failed attempt"]
    E -->|"yes"| G["One DB transaction: PENDING transaction and PENDING job"]
    G --> H["202 Accepted with reference"]
    H --> I["Dispatcher claims job"]
    I --> J["Worker marks PROCESSING"]
    J --> K["Lock job, transaction, sender limit row, accounts by ascending ID"]
    K --> L{"Hard rules pass?"}
    L -->|"no"| M["FAILED"]
    L -->|"yes"| N{"Risk level"}
    N -->|"LOW"| O["Debit, credit, ledger: SUCCESS"]
    N -->|"MEDIUM or HIGH"| P["FLAGGED, alert created, no money moved"]
    M --> Q["Job COMPLETED, audit, notify, commit"]
    O --> Q
    P --> Q
```

**Why it is safe**

- **Double spending:** `SELECT ... FOR UPDATE` on the accounts serialises debits. `@Version` and `CHECK (balance >= 0)` are backstops.
- **Daily limit across accounts:** the sender's `customer_limits` row is locked first, so two accounts of one customer cannot both slip under the limit.
- **Deadlocks:** every worker uses the same lock order. A deadlock that still occurs rolls back and is retried.
- **Duplicates:** unique `(initiator_id, idempotency_key)`, one job per transaction, and a status check under lock.
- **Isolation:** `READ_COMMITTED`, so checks made after a lock read the latest committed rows.

**Failure records.** A rejected submission is written to `audit_logs` in a `REQUIRES_NEW` transaction, so it survives the rollback. The failed-attempt rule counts these together with `FAILED` transactions.

## 10. Fraud detection workflow

```mermaid
flowchart TD
    A["FraudContext built from DB"] --> H["Hard rules: status, balance, maximum amount, daily limit"]
    H -->|"violated"| X["FAILED"]
    H -->|"passed"| R["Scored rules run independently"]
    R --> S["FraudRiskCalculator: sum of weights, capped at 100"]
    S --> T{"Score"}
    T -->|"0 to 29"| L["LOW: process"]
    T -->|"30 to 59"| M["MEDIUM: flag, apply configured policy"]
    T -->|"60 to 100"| G["HIGH: hold for analyst"]
```

| Rule | Type | Default | Weight |
|---|---|---|---|
| `LARGE_TRANSACTION` | Scored | amount above ₹50,000 | 30 |
| `RAPID_TRANSACTION` | Scored | 3 or more in 5 min | 25 |
| `NEW_BENEFICIARY` | Scored | above ₹10,000, added within 24 h | 20 |
| `MULTIPLE_FAILED` | Scored | 3 or more failures in 30 min | 15 |
| `UNUSUAL_FREQUENCY` | Scored | 10 or more in 24 h | 10 |
| `ACCOUNT_STATUS` | Hard | both accounts `ACTIVE` | none |
| `INSUFFICIENT_BALANCE` | Hard | balance covers amount | none |
| `MAX_AMOUNT` | Hard | ₹2,00,000 per transfer | none |
| `DAILY_LIMIT` | Hard | ₹5,00,000 per day (Asia/Kolkata) | none |

- **MEDIUM policy** (`system_settings`): `MANUAL_REVIEW` (default) or `CUSTOMER_VERIFY` (password re-entry, then requeue). HIGH always needs an analyst.
- **The engine only decides.** `FraudRuleEngine` returns an assessment. `TransactionProcessor` moves money.
- **Approval:** the analyst's decision requeues the same job. The worker skips scoring but reruns every hard rule.
- **Duplicate approval:** locks are taken as job, transaction, alert, and only `NEW`, `UNDER_REVIEW` or `ESCALATED` alerts can be decided.
- **Rejection:** the alert becomes `REJECTED` and the transaction `FAILED`. No money moves.
- A triggered rule never blocks a customer permanently.

## 11. Queue processing architecture

**In-memory versus persistent.** `BlockingQueue` lives in JVM memory and is emptied by a restart or crash. The `transaction_queue` table is the durable source of truth. The `BlockingQueue` is only a hand-off buffer between the dispatcher and the workers.

```mermaid
sequenceDiagram
    participant API
    participant DB as MySQL
    participant D as Dispatcher
    participant Q as BlockingQueue
    participant W as Worker
    API->>DB: insert transaction and job (PENDING)
    D->>DB: SELECT due jobs FOR UPDATE SKIP LOCKED
    D->>DB: CLAIMED, claim_token, lease_until
    D->>Q: offer(job id and token)
    W->>Q: take()
    W->>DB: tx 1: verify token, PROCESSING, attempts + 1
    W->>DB: tx 2: lock, check, move money, COMPLETED
```

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> CLAIMED: dispatcher claims
    CLAIMED --> PROCESSING: worker starts
    CLAIMED --> PENDING: offer fails or lease expires
    PROCESSING --> COMPLETED: decision committed
    PROCESSING --> PENDING: technical error or lease expired
    PROCESSING --> DEAD: 3 attempts used
    COMPLETED --> PENDING: analyst approves
```

| Concern | Handling |
|---|---|
| Overflow | Dispatcher claims no more than `remainingCapacity()`. The backlog waits in MySQL |
| Worker crash | Transaction 2 rolls back. A reaper returns expired leases to `PENDING` |
| Stale worker | A changed `claim_token` makes it discard the job |
| Retry | Technical errors only, after 5 s then 30 s. A third failure marks the job `DEAD` and the transaction `FAILED` |
| Restart | The dispatcher picks up `PENDING` jobs and expired leases |
| Shutdown | Stop dispatching, `shutdown()`, await 30 s, then `shutdownNow()` |

Defaults: 4 workers, capacity 100, poll every 500 ms, lease 60 s.

## 12. Backend folder structure

```text
securebank/
├── docs/
├── postman/
├── database/                    schema.sql, sample-data.sql
└── backend/
    ├── pom.xml
    └── src/
        ├── main/resources/application.properties
        ├── main/java/com/securebank/
        │   ├── SecureBankApplication.java
        │   ├── config/          Security, Cors, Queue, Scheduling, AppProperties
        │   ├── controller/      Auth, Profile, Account, Beneficiary, Transfer, Transaction,
        │   │                    Fraud, Admin, Analytics, Notification
        │   ├── service/         Auth, User, Account, Beneficiary, Transfer, Ledger, Statement, Settings
        │   ├── repository/      one per aggregate
        │   ├── entity/          entities and enums
        │   ├── dto/             request and response records by feature
        │   ├── security/        JwtService, JwtAuthFilter, UserPrincipal, RateLimitFilter
        │   ├── exception/       custom exceptions, ApiError, GlobalExceptionHandler
        │   ├── transaction/     TransactionProcessor, ProcessingOutcome
        │   ├── queue/           JobDispatcher, JobWorker, QueueJobService
        │   ├── fraud/           FraudRule, FraudRuleEngine, FraudDetectionService,
        │   │                    FraudRiskCalculator, FraudAlertService, rules/
        │   ├── notification/    NotificationService
        │   ├── scheduler/       LeaseRecovery, TokenCleanup
        │   ├── analytics/       AnalyticsService, AnalyticsRepository
        │   ├── audit/           AuditService
        │   └── util/            AccountNumberGenerator, ReferenceGenerator, CsvWriter
        └── test/java/com/securebank/    unit, integration, concurrency
```

`FraudRuleRepository` sits in `repository/` with the other repositories.

## 13. Frontend folder structure

```text
frontend/
├── package.json, vite.config.js, tailwind.config.js, index.html
└── src/
    ├── main.jsx, App.jsx, index.css
    ├── components/
    │   ├── common/          Button, Card, Badge, Skeleton, EmptyState, ErrorBoundary
    │   ├── layout/          AppShell, Sidebar, Topbar
    │   ├── dashboard/       StatCard, QuickTransfer, RecentTransactions
    │   ├── charts/          ChartCard, Line, Bar, Pie wrappers
    │   ├── tables/          DataTable, Pagination
    │   ├── forms/           Input, Select, DateRange, PasswordStrength
    │   ├── modals/          Modal, ConfirmDialog, TransactionDetail
    │   └── notifications/   NotificationBell, Toaster
    ├── pages/
    │   ├── auth/            Login, Register
    │   ├── customer/        Dashboard, Accounts, Transfer, Beneficiaries, Transactions,
    │   │                    Notifications, Profile
    │   ├── admin/           Dashboard, Users, Accounts, Transactions, FraudRules,
    │   │                    AuditLogs, Announcements, Reports
    │   └── analyst/         Dashboard, Alerts, Investigation
    ├── services/            api, auth, account, transaction, beneficiary, fraud,
    │                        analytics, notification, admin
    ├── context/             AuthContext, ThemeContext, NotificationContext
    ├── hooks/               usePolling, useFetch, useDebounce
    ├── routes/              AppRoutes, ProtectedRoute, RoleRoute
    ├── utils/               format, validators, constants
    └── assets/
```

## 14. Database table design

All tables use `BIGINT` keys (join and settings tables use natural or composite keys), `DATETIME(6)` UTC timestamps (`created_at`, and `updated_at` on mutable rows), `DECIMAL(19,2)` for money and `VARCHAR` status values with `CHECK` constraints.

| Table | Main columns | Constraints and indexes |
|---|---|---|
| `users` | email, phone, password_hash, full_name, address, active, token_version, version | unique email, unique phone |
| `roles` | name | unique name |
| `user_roles` | user_id, role_id | composite PK |
| `bank_accounts` | account_number, user_id, type, balance, status, version | unique number, `balance >= 0`, index user_id |
| `customer_limits` | user_id, daily_limit (null means global default) | PK user_id |
| `beneficiaries` | user_id, account_id, nickname, holder_name, status, verified_at | unique (user_id, account_id) |
| `transactions` | reference, initiator_id, type, source_id, destination_id, amount, description, status, risk_score, risk_level, idempotency_key, request_hash, failure_reason, executed_at, version | unique reference, unique (initiator_id, idempotency_key), `amount > 0`, indexes (source_id, created_at), (status, created_at) |
| `transaction_queue` | transaction_id, status, attempts, available_at, claim_token, lease_until, last_error, approved_by | unique transaction_id, indexes (status, available_at), (status, lease_until) |
| `ledger_entries` | transaction_id, account_id, direction, amount, balance_after | unique (transaction_id, account_id), index (account_id, created_at) |
| `fraud_rules` | code, type, weight, threshold_amount, threshold_count, window_minutes, enabled, version | unique code |
| `fraud_rule_hits` | transaction_id, rule_id, points, detail | unique (transaction_id, rule_id) |
| `fraud_alerts` | transaction_id, status, risk_score, risk_level, assigned_to, version | unique transaction_id, index (status, risk_level) |
| `fraud_investigations` | alert_id, analyst_id, action, from_status, to_status, note | index alert_id, append only |
| `system_settings` | setting_key, setting_value, updated_by | PK key |
| `notifications` | user_id, type, title, message, read_at | index (user_id, read_at, created_at) |
| `audit_logs` | user_id, action, entity_type, entity_id, details | indexes (user_id, created_at), (entity_type, entity_id) |
| `refresh_tokens` | user_id, token_hash, expires_at, revoked_at | unique token_hash |
| `login_history` | user_id, email, success, ip_address, user_agent | index (user_id, created_at) |

Transaction types are `TRANSFER`, `DEPOSIT` and `WITHDRAWAL`. Alert statuses are `NEW`, `UNDER_REVIEW`, `APPROVED`, `REJECTED` and `ESCALATED`.

## 15. REST API design

Conventions: base path `/api`; lists accept `page`, `size`, `sort`; date filters use `from` and `to`. Errors return `{timestamp, status, code, message, path, fieldErrors}`. **C** = customer, **F** = fraud analyst, **A** = admin, **Auth** = any signed-in user.

| Method and path | Role | Purpose |
|---|---|---|
| `GET /auth/csrf` | Public | Issue CSRF token |
| `POST /auth/register`, `/auth/login`, `/auth/refresh` | Public | Register, sign in, renew |
| `POST /auth/logout` | Auth | Revoke session |
| `GET`, `PUT /profile` | Auth | View and edit |
| `PUT /profile/password` | Auth | Change password |
| `GET /profile/login-history` | Auth | Login history |
| `GET`, `POST /accounts` | C | List and open |
| `GET /accounts/{id}` | C | Own account |
| `GET /accounts/{id}/statement` | C | Statement |
| `GET /accounts/{id}/statement.csv` | C | CSV export |
| `GET`, `POST /beneficiaries` | C | List and add |
| `PUT`, `DELETE /beneficiaries/{id}` | C | Edit and remove |
| `POST /beneficiaries/{id}/verify` | C | Verify with password |
| `POST /transfers` | C | Submit (`Idempotency-Key`), 202 |
| `GET /transfers/{reference}` | C | Poll status |
| `POST /transfers/{reference}/verify` | C | Step-up verification |
| `GET /transactions`, `/transactions/{reference}` | C | Own history and detail |
| `GET /transactions/export.csv` | C | Filtered CSV |
| `GET /fraud/alerts`, `/fraud/alerts/{id}` | F, A | Queue and detail |
| `PATCH /fraud/alerts/{id}/status` | F | Under review or escalated |
| `POST /fraud/alerts/{id}/notes` | F | Add note |
| `POST /fraud/alerts/{id}/approve`, `/reject` | F | Decide |
| `GET`, `POST /admin/users` | A | List users, create staff |
| `PATCH /admin/users/{id}/status` | A | Activate or deactivate |
| `PUT /admin/users/{id}/roles` | A | Manage roles |
| `PUT /admin/users/{id}/daily-limit` | A | Customer limit |
| `GET /admin/accounts` | A | All accounts |
| `PATCH /admin/accounts/{id}/status` | A | Block, unblock, close |
| `POST /admin/accounts/{id}/deposits`, `/withdrawals` | A | Teller operations (`Idempotency-Key`) |
| `GET /admin/transactions` | A | Monitoring |
| `GET /admin/fraud-rules`, `PUT /admin/fraud-rules/{id}` | A | Rule configuration |
| `GET`, `PUT /admin/settings` | A | Thresholds and policy |
| `GET /admin/audit-logs` | A | Audit trail |
| `POST /admin/announcements` | A | Broadcast |
| `GET /admin/system/queue` | A | Queue health |
| `GET /notifications` | Auth | History and unread count |
| `PATCH /notifications/{id}/read`, `/notifications/read-all` | Auth | Mark read |
| `GET /analytics/customer/overview`, `/customer/transactions` | C | Own analytics |
| `GET /analytics/admin/overview` | A | Totals |
| `GET /analytics/transactions/daily`, `/monthly`, `/status`, `/cash-flow` | A | Charts |
| `GET /analytics/fraud/overview`, `/trends`, `/risk-distribution` | F, A | Fraud charts |

## Phase roadmap: all 22 points

| Phase | Work | What gets built | Done when | Status |
|---|---|---|---|---|
| 1 | Planning and architecture | This document | Diagrams render | Done |
| 2 | Database design and MySQL configuration | `schema.sql`, `sample-data.sql`, datasource settings | Both scripts load into MySQL 8 | Done |
| 3 | Spring Boot backend setup | `pom.xml`, packages, entities, error handling | Application starts and connects | Code written, not yet run |
| 4 | Authentication and Spring Security | Register, login, JWT cookies, BCrypt, roles, CSRF | Login works, wrong role gets 403 | Code written, not yet run |
| 5 | Customer and account management | Profile, password, accounts, statements | Customer sees only own accounts | Code written, not yet run |
| 6 | Beneficiary management | Add, edit, verify, soft delete | Duplicate beneficiary rejected | Code written, not yet run |
| 7 | Fund transfer and atomic processing | Transfer API, idempotency, ledger, locking | Failed credit rolls back the debit | Code written, not yet run |
| 8 | BlockingQueue and ExecutorService | Dispatcher, worker pool, shutdown | Several workers process jobs together | Code written, not yet run |
| 9 | Persistent queue and recovery | Claiming, leases, retry, stuck jobs | Pending jobs finish after restart | Code written, not yet run |
| 10 | Rule-based fraud detection | Hard and scored rules, risk calculator | Each rule and risk boundary tested | Code written, not yet run |
| 11 | Fraud analyst APIs | Alerts, notes, approve, reject, escalate | Second approval is rejected | Code written, not yet run |
| 12 | Admin APIs | Users, accounts, teller, rules, settings | Rule change applies to next transfer | Code written, not yet run |
| 13 | Notifications and audit logs | Events, read status, audit trail | Actions appear with no secrets | Code written, not yet run |
| 14 | Analytics and reporting APIs | Aggregation queries with date filters | Totals match SQL results | Code written, not yet run |
| 15 | React setup and design system | Vite, Tailwind, themes, layout, routes | Dark and light mode work | Built, tested with a fake API |
| 16 | Customer frontend | Dashboard, accounts, transfer steps, history | Full transfer from the browser | Built, tested with a fake API |
| 17 | Admin frontend | Management pages and rule editor | Every form saves through the API | Built, tested with a fake API |
| 18 | Fraud analyst frontend | Dashboard, alerts, investigation page | Approve and reject from the browser | Built, tested with a fake API |
| 19 | Interactive analytics and charts | Recharts with filters, loading and empty states | Charts change with real data | Built, tested with a fake API |
| 20 | Backend and frontend integration | End-to-end fixes, polling, error states | All three roles complete their flows | Code written, not yet run |
| 21 | JUnit, Mockito, integration and concurrency tests | Test suite, Postman collection | Parallel transfers never overdraw | Code written, not yet run |
| 22 | Documentation and final execution | README, API docs, diagrams, credentials | Clean setup from scratch runs | Code written, not yet run |

Tests are written alongside each phase. Phase 21 completes them and runs the whole suite.

**Tools to install before Phase 2:** JDK 21, Maven 3.9+, MySQL 8, Node.js (current LTS), Git, Postman. Docker is optional and lets the concurrency tests run against a throwaway MySQL.

To view the diagrams, open this file in GitHub or in VS Code with a Mermaid preview extension.

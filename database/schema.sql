-- SecureBank schema (MySQL 8.0.16+, needed for enforced CHECK constraints).
-- All DATETIME values are UTC.
CREATE DATABASE IF NOT EXISTS securebank_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE securebank_db;

CREATE TABLE users (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    email          VARCHAR(150) NOT NULL,
    phone          VARCHAR(15)  NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(120) NOT NULL,
    address        VARCHAR(255),
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    token_version  INT          NOT NULL DEFAULT 0,
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone)
);

CREATE TABLE roles (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_roles_name UNIQUE (name),
    CONSTRAINT ck_roles_name CHECK (name IN ('CUSTOMER','ADMIN','FRAUD_ANALYST'))
);

CREATE TABLE user_roles (
    user_id    BIGINT      NOT NULL,
    role_id    BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE TABLE bank_accounts (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_number CHAR(12)      NOT NULL,
    user_id        BIGINT        NOT NULL,
    type           VARCHAR(20)   NOT NULL,
    balance        DECIMAL(19,2) NOT NULL DEFAULT 0.00,
    status         VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    version        BIGINT        NOT NULL DEFAULT 0,
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_accounts_number UNIQUE (account_number),
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_accounts_type CHECK (type IN ('SAVINGS','CURRENT')),
    CONSTRAINT ck_accounts_balance CHECK (balance >= 0),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE','BLOCKED','CLOSED')),
    CONSTRAINT ck_accounts_closed CHECK (status <> 'CLOSED' OR balance = 0),
    INDEX ix_accounts_user (user_id)
);

-- daily_limit NULL means "use the global DAILY_LIMIT rule".
CREATE TABLE customer_limits (
    user_id     BIGINT PRIMARY KEY,
    daily_limit DECIMAL(19,2),
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_limits_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_limits_positive CHECK (daily_limit IS NULL OR daily_limit > 0)
);

CREATE TABLE beneficiaries (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    account_id  BIGINT       NOT NULL,
    nickname    VARCHAR(60)  NOT NULL,
    holder_name VARCHAR(120) NOT NULL,
    status      VARCHAR(30)  NOT NULL DEFAULT 'PENDING_VERIFICATION',
    verified_at DATETIME(6),
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_beneficiary UNIQUE (user_id, account_id),
    CONSTRAINT fk_beneficiary_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_beneficiary_account FOREIGN KEY (account_id) REFERENCES bank_accounts (id),
    CONSTRAINT ck_beneficiary_status CHECK (status IN ('PENDING_VERIFICATION','VERIFIED','REMOVED'))
);

CREATE TABLE transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference       VARCHAR(30)   NOT NULL,
    initiator_id    BIGINT        NOT NULL,
    type            VARCHAR(20)   NOT NULL,
    source_id       BIGINT,
    destination_id  BIGINT,
    amount          DECIMAL(19,2) NOT NULL,
    description     VARCHAR(255),
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    risk_score      INT,
    risk_level      VARCHAR(10),
    idempotency_key VARCHAR(64)   NOT NULL,
    request_hash    CHAR(64)      NOT NULL,
    failure_reason  VARCHAR(255),
    executed_at     DATETIME(6),
    version         BIGINT        NOT NULL DEFAULT 0,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_tx_reference UNIQUE (reference),
    CONSTRAINT uk_tx_idempotency UNIQUE (initiator_id, idempotency_key),
    CONSTRAINT fk_tx_initiator FOREIGN KEY (initiator_id) REFERENCES users (id),
    CONSTRAINT fk_tx_source FOREIGN KEY (source_id) REFERENCES bank_accounts (id),
    CONSTRAINT fk_tx_destination FOREIGN KEY (destination_id) REFERENCES bank_accounts (id),
    CONSTRAINT ck_tx_amount CHECK (amount > 0),
    CONSTRAINT ck_tx_status CHECK (status IN ('PENDING','PROCESSING','SUCCESS','FAILED','FLAGGED')),
    CONSTRAINT ck_tx_risk_score CHECK (risk_score BETWEEN 0 AND 100),
    CONSTRAINT ck_tx_risk_level CHECK (risk_level IN ('LOW','MEDIUM','HIGH')),
    CONSTRAINT ck_tx_accounts CHECK (
        (type = 'TRANSFER' AND source_id IS NOT NULL AND destination_id IS NOT NULL AND source_id <> destination_id)
        OR (type = 'DEPOSIT' AND source_id IS NULL AND destination_id IS NOT NULL)
        OR (type = 'WITHDRAWAL' AND source_id IS NOT NULL AND destination_id IS NULL)),
    INDEX ix_tx_initiator_created (initiator_id, created_at),
    INDEX ix_tx_source_created (source_id, created_at),
    INDEX ix_tx_destination_created (destination_id, created_at),
    INDEX ix_tx_status_created (status, created_at),
    INDEX ix_tx_created (created_at)
);

CREATE TABLE transaction_queue (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT      NOT NULL,
    status         VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts       INT         NOT NULL DEFAULT 0,
    available_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    claim_token    CHAR(36),
    lease_until    DATETIME(6),
    last_error     VARCHAR(500),
    approved_by    BIGINT,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_queue_tx UNIQUE (transaction_id),
    CONSTRAINT fk_queue_tx FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_queue_approver FOREIGN KEY (approved_by) REFERENCES users (id),
    CONSTRAINT ck_queue_status CHECK (status IN ('PENDING','CLAIMED','PROCESSING','COMPLETED','DEAD')),
    CONSTRAINT ck_queue_attempts CHECK (attempts >= 0),
    INDEX ix_queue_due (status, available_at),
    INDEX ix_queue_lease (status, lease_until)
);

CREATE TABLE ledger_entries (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT        NOT NULL,
    account_id     BIGINT        NOT NULL,
    direction      VARCHAR(6)    NOT NULL,
    amount         DECIMAL(19,2) NOT NULL,
    balance_after  DECIMAL(19,2) NOT NULL,
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_ledger_tx_account UNIQUE (transaction_id, account_id),
    CONSTRAINT fk_ledger_tx FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_ledger_account FOREIGN KEY (account_id) REFERENCES bank_accounts (id),
    CONSTRAINT ck_ledger_direction CHECK (direction IN ('DEBIT','CREDIT')),
    CONSTRAINT ck_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_balance CHECK (balance_after >= 0),
    INDEX ix_ledger_account_created (account_id, created_at)
);

CREATE TABLE fraud_rules (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    code             VARCHAR(40)   NOT NULL,
    name             VARCHAR(100)  NOT NULL,
    type             VARCHAR(10)   NOT NULL,
    weight           INT           NOT NULL DEFAULT 0,
    threshold_amount DECIMAL(19,2),
    threshold_count  INT,
    window_minutes   INT,
    enabled          BOOLEAN       NOT NULL DEFAULT TRUE,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_rules_code UNIQUE (code),
    CONSTRAINT ck_rules_type CHECK (type IN ('HARD','SCORED')),
    CONSTRAINT ck_rules_weight CHECK (weight BETWEEN 0 AND 100),
    CONSTRAINT ck_rules_amount CHECK (threshold_amount > 0),
    CONSTRAINT ck_rules_count CHECK (threshold_count > 0),
    CONSTRAINT ck_rules_window CHECK (window_minutes > 0)
);

CREATE TABLE fraud_rule_hits (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT       NOT NULL,
    rule_id        BIGINT       NOT NULL,
    points         INT          NOT NULL,
    detail         VARCHAR(255) NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_hits UNIQUE (transaction_id, rule_id),
    CONSTRAINT fk_hits_tx FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_hits_rule FOREIGN KEY (rule_id) REFERENCES fraud_rules (id)
);

CREATE TABLE fraud_alerts (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT      NOT NULL,
    status         VARCHAR(20) NOT NULL DEFAULT 'NEW',
    risk_score     INT         NOT NULL,
    risk_level     VARCHAR(10) NOT NULL,
    assigned_to    BIGINT,
    version        BIGINT      NOT NULL DEFAULT 0,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_alerts_tx UNIQUE (transaction_id),
    CONSTRAINT fk_alerts_tx FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_alerts_assignee FOREIGN KEY (assigned_to) REFERENCES users (id),
    CONSTRAINT ck_alerts_status CHECK (status IN ('NEW','UNDER_REVIEW','APPROVED','REJECTED','ESCALATED')),
    CONSTRAINT ck_alerts_score CHECK (risk_score BETWEEN 0 AND 100),
    CONSTRAINT ck_alerts_level CHECK (risk_level IN ('LOW','MEDIUM','HIGH')),
    INDEX ix_alerts_status_level (status, risk_level),
    INDEX ix_alerts_created (created_at)
);

CREATE TABLE fraud_investigations (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    alert_id    BIGINT        NOT NULL,
    analyst_id  BIGINT        NOT NULL,
    action      VARCHAR(30)   NOT NULL,
    from_status VARCHAR(20)   NOT NULL,
    to_status   VARCHAR(20)   NOT NULL,
    note        VARCHAR(1000),
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_inv_alert FOREIGN KEY (alert_id) REFERENCES fraud_alerts (id),
    CONSTRAINT fk_inv_analyst FOREIGN KEY (analyst_id) REFERENCES users (id),
    CONSTRAINT ck_inv_action CHECK (action IN ('STATUS_CHANGE','NOTE','APPROVE','REJECT','ESCALATE')),
    INDEX ix_inv_alert (alert_id)
);

CREATE TABLE system_settings (
    setting_key   VARCHAR(60)  PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    updated_by    BIGINT,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_settings_user FOREIGN KEY (updated_by) REFERENCES users (id)
);

CREATE TABLE notifications (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(40)  NOT NULL,
    title      VARCHAR(150) NOT NULL,
    message    VARCHAR(500) NOT NULL,
    read_at    DATETIME(6),
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_notifications_type CHECK (type IN
        ('TRANSACTION_SUCCESS','TRANSACTION_FAILED','FRAUD_ALERT','BENEFICIARY_ADDED','ACCOUNT_STATUS','ANNOUNCEMENT')),
    INDEX ix_notifications_user (user_id, read_at, created_at)
);

CREATE TABLE audit_logs (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id   BIGINT,
    details     JSON,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_audit_user_created (user_id, created_at),
    INDEX ix_audit_entity (entity_type, entity_id),
    INDEX ix_audit_created (created_at)
);

CREATE TABLE refresh_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_refresh_user (user_id),
    INDEX ix_refresh_expires (expires_at)
);

CREATE TABLE login_history (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    email      VARCHAR(150) NOT NULL,
    success    BOOLEAN      NOT NULL,
    ip_address VARCHAR(45),
    user_agent VARCHAR(255),
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_login_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_login_user_created (user_id, created_at)
);

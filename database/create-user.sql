-- Least-privilege application user for LOCAL development. Run as root, AFTER schema.sql.
-- Change the password, and use the same value in the DB_PASSWORD environment variable.
CREATE USER IF NOT EXISTS 'securebank_app'@'localhost' IDENTIFIED BY 'ChangeMe_Local_123!';

-- Read and add everywhere.
GRANT SELECT, INSERT ON securebank_db.* TO 'securebank_app'@'localhost';

-- Change rows only where the application needs to. ledger_entries, audit_logs, fraud_investigations,
-- fraud_rule_hits and login_history get no UPDATE or DELETE, so their history is append-only.
GRANT UPDATE ON securebank_db.users TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.bank_accounts TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.customer_limits TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.beneficiaries TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.transactions TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.transaction_queue TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.fraud_rules TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.fraud_alerts TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.system_settings TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.notifications TO 'securebank_app'@'localhost';
GRANT UPDATE ON securebank_db.refresh_tokens TO 'securebank_app'@'localhost';

-- The only rows the application ever deletes.
GRANT DELETE ON securebank_db.user_roles TO 'securebank_app'@'localhost';
GRANT DELETE ON securebank_db.refresh_tokens TO 'securebank_app'@'localhost';

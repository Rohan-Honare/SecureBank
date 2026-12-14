-- Fictional test data only. Load once, after schema.sql.
USE securebank_db;
SET time_zone = '+00:00';
SET @now = UTC_TIMESTAMP(6);
START TRANSACTION;

INSERT INTO roles (id, name) VALUES (1,'CUSTOMER'), (2,'ADMIN'), (3,'FRAUD_ANALYST');

-- Passwords: Admin@123, Analyst@123, Customer@123 (BCrypt, strength 12)
INSERT INTO users (id, email, phone, password_hash, full_name, address) VALUES
(1,'admin@securebank.test','9000000001','$2a$12$5HQZSfMqlm8DapRgB5UDAODcBlzZGV9DXxerQzaNm.jupOGwC.Jxi','Neha Kulkarni','Pune'),
(2,'analyst@securebank.test','9000000002','$2a$12$cgkAy.nKKGJlSWvJLeFpEeLBTVHf9kkPQMKY6kWk9IfuGgBMWk8Dq','Vikram Joshi','Nagpur'),
(3,'aarav@securebank.test','9000000003','$2a$12$5JLDpOQiSNRCj0761YCEXuV87NdeL1EMqU2MwasjJSS8LyfmL7Epq','Aarav Sharma','Mumbai'),
(4,'priya@securebank.test','9000000004','$2a$12$5JLDpOQiSNRCj0761YCEXuV87NdeL1EMqU2MwasjJSS8LyfmL7Epq','Priya Patil','Akola'),
(5,'kabir@securebank.test','9000000005','$2a$12$5JLDpOQiSNRCj0761YCEXuV87NdeL1EMqU2MwasjJSS8LyfmL7Epq','Kabir Deshmukh','Amravati');

INSERT INTO user_roles (user_id, role_id) VALUES (1,2), (2,3), (3,1), (4,1), (5,1);
INSERT INTO customer_limits (user_id, daily_limit) VALUES (3,NULL), (4,NULL), (5,200000.00);

INSERT INTO bank_accounts (id, account_number, user_id, type, balance, status, created_at) VALUES
(1,'501000000001',3,'SAVINGS',259500.00,'ACTIVE', @now - INTERVAL 30 DAY),
(2,'501000000002',3,'CURRENT', 47000.00,'ACTIVE', @now - INTERVAL 29 DAY),
(3,'501000000003',4,'SAVINGS', 27500.00,'ACTIVE', @now - INTERVAL 28 DAY),
(4,'501000000004',5,'SAVINGS', 53000.00,'ACTIVE', @now - INTERVAL 27 DAY),
(5,'501000000005',5,'CURRENT',  5000.00,'BLOCKED',@now - INTERVAL 26 DAY);

INSERT INTO beneficiaries (id, user_id, account_id, nickname, holder_name, status, verified_at, created_at) VALUES
(1,3,3,'Priya','Priya Patil','VERIFIED',     @now - INTERVAL 14 DAY,  @now - INTERVAL 14 DAY),
(2,4,4,'Kabir','Kabir Deshmukh','VERIFIED',  @now - INTERVAL 11 DAY,  @now - INTERVAL 11 DAY),
(3,5,1,'Aarav','Aarav Sharma','VERIFIED',    @now - INTERVAL 8 DAY,   @now - INTERVAL 8 DAY),
(4,4,1,'Aarav','Aarav Sharma','VERIFIED',    @now - INTERVAL 7 DAY,   @now - INTERVAL 7 DAY),
(5,3,4,'Kabir K','Kabir Deshmukh','VERIFIED',@now - INTERVAL 26 HOUR, @now - INTERVAL 26 HOUR),
(6,5,3,'Priya P','Priya Patil','VERIFIED',   @now - INTERVAL 6 HOUR,  @now - INTERVAL 6 HOUR);

INSERT INTO fraud_rules (id, code, name, type, weight, threshold_amount, threshold_count, window_minutes) VALUES
(1,'LARGE_TRANSACTION','Large transaction','SCORED',30,50000.00,NULL,NULL),
(2,'RAPID_TRANSACTION','Rapid transfers','SCORED',25,NULL,3,5),
(3,'NEW_BENEFICIARY','Large amount to new beneficiary','SCORED',20,10000.00,NULL,1440),
(4,'MULTIPLE_FAILED','Repeated failed transfers','SCORED',15,NULL,3,30),
(5,'UNUSUAL_FREQUENCY','Unusual transaction frequency','SCORED',10,NULL,10,1440),
(6,'ACCOUNT_STATUS','Account must be active','HARD',0,NULL,NULL,NULL),
(7,'INSUFFICIENT_BALANCE','Sufficient balance required','HARD',0,NULL,NULL,NULL),
(8,'MAX_AMOUNT','Maximum amount per transfer','HARD',0,200000.00,NULL,NULL),
(9,'DAILY_LIMIT','Default daily transfer limit','HARD',0,500000.00,NULL,NULL);

INSERT INTO system_settings (setting_key, setting_value) VALUES
('risk.medium.min-score','30'),
('risk.high.min-score','60'),
('risk.medium.policy','MANUAL_REVIEW');

INSERT INTO transactions
(id, reference, initiator_id, type, source_id, destination_id, amount, description, status,
 risk_score, risk_level, idempotency_key, request_hash, failure_reason, executed_at, created_at)
SELECT s.id, CONCAT('SBTXN', LPAD(s.id,10,'0')), s.initiator, s.type, s.src, s.dst, s.amount, s.descr, s.status,
       s.score, s.lvl, CONCAT('seed-',s.id), SHA2(CONCAT('seed-',s.id),256), s.reason,
       IF(s.status='SUCCESS', @now - INTERVAL s.mins MINUTE, NULL), @now - INTERVAL s.mins MINUTE
FROM (
  SELECT 1 id, 1 initiator, 'DEPOSIT' type, NULL src, 1 dst, 200000.00 amount, 'Opening deposit' descr, 'SUCCESS' status, NULL score, NULL lvl, NULL reason, 28800 mins
  UNION ALL SELECT 2,1,'DEPOSIT',NULL,2,50000.00,'Opening deposit','SUCCESS',NULL,NULL,NULL,27360
  UNION ALL SELECT 3,1,'DEPOSIT',NULL,3,80000.00,'Opening deposit','SUCCESS',NULL,NULL,NULL,25920
  UNION ALL SELECT 4,1,'DEPOSIT',NULL,4,60000.00,'Opening deposit','SUCCESS',NULL,NULL,NULL,24480
  UNION ALL SELECT 5,1,'DEPOSIT',NULL,5,5000.00,'Opening deposit','SUCCESS',NULL,NULL,NULL,23040
  UNION ALL SELECT 6,3,'TRANSFER',1,3,5000.00,'Rent share','SUCCESS',0,'LOW',NULL,17280
  UNION ALL SELECT 7,4,'TRANSFER',3,4,2500.00,'Books','SUCCESS',0,'LOW',NULL,12960
  UNION ALL SELECT 8,5,'TRANSFER',4,1,7500.00,'Trip expenses','SUCCESS',0,'LOW',NULL,8640
  UNION ALL SELECT 9,1,'WITHDRAWAL',2,NULL,3000.00,'Cash withdrawal','SUCCESS',NULL,NULL,NULL,5760
  UNION ALL SELECT 10,3,'TRANSFER',2,3,60000.00,'Advance payment','FAILED',NULL,NULL,'INSUFFICIENT_BALANCE',4320
  UNION ALL SELECT 11,3,'TRANSFER',1,4,75000.00,'Equipment purchase','FLAGGED',50,'MEDIUM',NULL,1440
  UNION ALL SELECT 12,4,'TRANSFER',3,1,55000.00,'Loan repayment','SUCCESS',30,'MEDIUM',NULL,2880
  UNION ALL SELECT 13,5,'TRANSFER',4,1,1000.00,'Snacks','SUCCESS',0,'LOW',NULL,303
  UNION ALL SELECT 14,5,'TRANSFER',4,1,1000.00,'Fuel','SUCCESS',0,'LOW',NULL,302
  UNION ALL SELECT 15,5,'TRANSFER',4,3,51000.00,'Urgent transfer','FLAGGED',75,'HIGH',NULL,300
) s;

INSERT INTO ledger_entries (transaction_id, account_id, direction, amount, balance_after, created_at)
SELECT t.id, v.account_id, v.direction, t.amount, v.balance_after, t.executed_at
FROM (
  SELECT 1 tx, 1 account_id, 'CREDIT' direction, 200000.00 balance_after
  UNION ALL SELECT 2,2,'CREDIT',50000.00
  UNION ALL SELECT 3,3,'CREDIT',80000.00
  UNION ALL SELECT 4,4,'CREDIT',60000.00
  UNION ALL SELECT 5,5,'CREDIT',5000.00
  UNION ALL SELECT 6,1,'DEBIT',195000.00
  UNION ALL SELECT 6,3,'CREDIT',85000.00
  UNION ALL SELECT 7,3,'DEBIT',82500.00
  UNION ALL SELECT 7,4,'CREDIT',62500.00
  UNION ALL SELECT 8,4,'DEBIT',55000.00
  UNION ALL SELECT 8,1,'CREDIT',202500.00
  UNION ALL SELECT 9,2,'DEBIT',47000.00
  UNION ALL SELECT 12,3,'DEBIT',27500.00
  UNION ALL SELECT 12,1,'CREDIT',257500.00
  UNION ALL SELECT 13,4,'DEBIT',54000.00
  UNION ALL SELECT 13,1,'CREDIT',258500.00
  UNION ALL SELECT 14,4,'DEBIT',53000.00
  UNION ALL SELECT 14,1,'CREDIT',259500.00
) v JOIN transactions t ON t.id = v.tx;

INSERT INTO transaction_queue (transaction_id, status, attempts, available_at, approved_by, created_at)
SELECT id, 'COMPLETED', 1, created_at, IF(id=12, 2, NULL), created_at FROM transactions WHERE type='TRANSFER';

INSERT INTO fraud_rule_hits (transaction_id, rule_id, points, detail) VALUES
(11,1,30,'Amount 75000.00 is above 50000.00'),
(11,3,20,'Beneficiary was added within the last 24 hours'),
(12,1,30,'Amount 55000.00 is above 50000.00'),
(15,1,30,'Amount 51000.00 is above 50000.00'),
(15,2,25,'3 transfers within 5 minutes'),
(15,3,20,'Beneficiary was added within the last 24 hours');

INSERT INTO fraud_alerts (id, transaction_id, status, risk_score, risk_level, assigned_to, created_at) VALUES
(1,11,'NEW',50,'MEDIUM',NULL, @now - INTERVAL 1440 MINUTE),
(2,12,'APPROVED',30,'MEDIUM',2, @now - INTERVAL 2880 MINUTE),
(3,15,'UNDER_REVIEW',75,'HIGH',2, @now - INTERVAL 300 MINUTE);

INSERT INTO fraud_investigations (alert_id, analyst_id, action, from_status, to_status, note, created_at) VALUES
(2,2,'STATUS_CHANGE','NEW','UNDER_REVIEW','Checking payment history', @now - INTERVAL 2870 MINUTE),
(2,2,'APPROVE','UNDER_REVIEW','APPROVED','Customer confirmed the loan repayment', @now - INTERVAL 2880 MINUTE + INTERVAL 30 MINUTE),
(3,2,'STATUS_CHANGE','NEW','UNDER_REVIEW','Burst of transfers followed by a large amount', @now - INTERVAL 280 MINUTE);

UPDATE transactions SET executed_at = @now - INTERVAL 2850 MINUTE WHERE id = 12;
UPDATE ledger_entries SET created_at = @now - INTERVAL 2850 MINUTE WHERE transaction_id = 12;

INSERT INTO notifications (user_id, type, title, message, read_at, created_at) VALUES
(3,'FRAUD_ALERT','Transfer under review','Your transfer of INR 75000.00 is being reviewed.',NULL,@now - INTERVAL 1440 MINUTE),
(3,'TRANSACTION_FAILED','Transfer failed','Transfer of INR 60000.00 failed: insufficient balance.',@now - INTERVAL 2 DAY,@now - INTERVAL 4320 MINUTE),
(4,'TRANSACTION_SUCCESS','Transfer successful','Your transfer of INR 55000.00 was completed.',NULL,@now - INTERVAL 2850 MINUTE),
(5,'ACCOUNT_STATUS','Account blocked','Account ending 0005 has been blocked.',NULL,@now - INTERVAL 10 DAY),
(2,'FRAUD_ALERT','New high-risk alert','Transaction SBTXN0000000015 scored 75.',NULL,@now - INTERVAL 300 MINUTE),
(3,'ANNOUNCEMENT','Welcome to SecureBank','This is a demonstration system with fictional data.',NULL,@now - INTERVAL 15 DAY);

INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details, created_at) VALUES
(1,'ACCOUNT_STATUS_CHANGED','ACCOUNT',5,JSON_OBJECT('from','ACTIVE','to','BLOCKED'),@now - INTERVAL 10 DAY),
(3,'TRANSFER_FAILED','TRANSACTION',10,JSON_OBJECT('reason','INSUFFICIENT_BALANCE'),@now - INTERVAL 4320 MINUTE),
(2,'FRAUD_APPROVED','FRAUD_ALERT',2,JSON_OBJECT('transaction',12),@now - INTERVAL 2850 MINUTE);

COMMIT;

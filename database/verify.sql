-- Integrity checks. Every query should return NO rows.
USE securebank_db;

-- 1. Balance differs from credits minus debits
SELECT a.account_number, a.balance,
       COALESCE(SUM(IF(l.direction='CREDIT', l.amount, -l.amount)),0) AS ledger_balance
FROM bank_accounts a LEFT JOIN ledger_entries l ON l.account_id = a.id
GROUP BY a.id, a.account_number, a.balance
HAVING a.balance <> ledger_balance;

-- 2. Successful transaction with missing or extra ledger entries
SELECT t.reference, COUNT(l.id) AS entries
FROM transactions t LEFT JOIN ledger_entries l ON l.transaction_id = t.id
WHERE t.status = 'SUCCESS'
GROUP BY t.id, t.reference, t.type
HAVING entries <> IF(t.type='TRANSFER', 2, 1);

-- 3. Money moved for a transaction that did not succeed
SELECT DISTINCT t.reference, t.status
FROM transactions t JOIN ledger_entries l ON l.transaction_id = t.id
WHERE t.status <> 'SUCCESS';

-- 4. Running balance in a ledger row does not follow from the rows before it
SELECT account_id, transaction_id, balance_after, expected
FROM (SELECT account_id, transaction_id, balance_after,
             SUM(IF(direction='CREDIT', amount, -amount))
                 OVER (PARTITION BY account_id ORDER BY created_at, id) AS expected
      FROM ledger_entries) r
WHERE balance_after <> expected;

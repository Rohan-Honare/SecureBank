# Phase 2: Database and MySQL configuration

## Files

```text
securebank/
├── database/
│   ├── schema.sql          18 tables, constraints, indexes
│   ├── sample-data.sql     fictional users, accounts, transactions, alerts
│   ├── create-user.sql     least-privilege application user
│   └── verify.sql          integrity checks
└── backend/src/main/resources/
    └── application.properties
```

## Setup

Run from the `securebank` folder. These commands work in PowerShell, CMD and bash; each asks for the MySQL root password.

```bash
mysql -u root -p -e "source database/schema.sql"
mysql -u root -p -e "source database/sample-data.sql"
mysql -u root -p -e "source database/create-user.sql"
mysql -u root -p -e "source database/verify.sql"
```

The last command should print nothing. To start again, run `DROP DATABASE securebank_db;` and repeat. This erases all data in that database.

## Environment variables

Needed when the backend starts (Phase 3 onwards). `JWT_SECRET` must be a random value of at least 32 characters. Never commit it.

```powershell
# Windows PowerShell
$env:DB_PASSWORD = "ChangeMe_Local_123!"
$env:JWT_SECRET  = "<your random 32+ character value>"
```

```bash
# Linux or macOS
export DB_PASSWORD='ChangeMe_Local_123!'
export JWT_SECRET="$(openssl rand -base64 48)"
```

## Local test credentials

Sample data only.

| Role | Email | Password |
|---|---|---|
| Admin | admin@securebank.test | Admin@123 |
| Fraud analyst | analyst@securebank.test | Analyst@123 |
| Customer | aarav@securebank.test | Customer@123 |
| Customer | priya@securebank.test | Customer@123 |
| Customer | kabir@securebank.test | Customer@123 |

## How the design protects money

- `CHECK (balance >= 0)` rejects a negative balance even if Java code has a bug.
- `UNIQUE (initiator_id, idempotency_key)` blocks a repeated submission.
- `UNIQUE (transaction_id)` on `transaction_queue` allows one job per transaction.
- `ledger_entries` records every movement, so balances can be reconciled.
- The application user cannot change or delete ledger, audit or investigation history.
- `version` columns support optimistic locking.

## Interview point

*Why both `CHECK` constraints and Java validation?* Java gives the user a clear error. The database is the last line of defence when two requests race or the code is wrong.

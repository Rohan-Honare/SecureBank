# SecureBank

Banking management and intelligent rule-based fraud detection system.
Java 21, Spring Boot 3.5, Spring Security, JPA, MySQL 8, React 18, Vite, Tailwind.

## Verification status (read first)

| Part | Status |
|---|---|
| `database/*.sql` | Run and tested on MySQL 8.0 |
| Frontend | Builds; every page loads in a browser against a **fake** API |
| Fraud rules and analytics SQL | Run here with small stand-ins for Spring |
| **Spring Boot backend and JUnit tests** | **Not compiled or run.** The build environment could not reach Maven Central |

Run `mvn test` first. Fix or report any errors before relying on the backend. Frontend and backend have not yet been run together.

## Prerequisites

JDK 21, Maven 3.9+, MySQL 8.0.16+, Node.js 20+.

## Setup

**1. Database** (from the project root; asks for the MySQL root password)

```bash
mysql -u root -p -e "source database/schema.sql"
mysql -u root -p -e "source database/sample-data.sql"
mysql -u root -p -e "source database/create-user.sql"
```

**2. Backend** (port 8080)

```powershell
# Windows PowerShell
cd backend
$env:DB_PASSWORD = "ChangeMe_Local_123!"
$env:JWT_SECRET  = "replace-this-with-your-own-random-32+-characters"
$env:COOKIE_SECURE = "false"     # local HTTP only
mvn spring-boot:run
```

```bash
# Linux or macOS
cd backend
export DB_PASSWORD='ChangeMe_Local_123!' JWT_SECRET="$(openssl rand -base64 48)" COOKIE_SECURE=false
mvn spring-boot:run
```

**3. Frontend** (port 5173)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173.

## Test credentials (local sample data only)

| Role | Email | Password |
|---|---|---|
| Admin | admin@securebank.test | Admin@123 |
| Fraud analyst | analyst@securebank.test | Analyst@123 |
| Customer | aarav@securebank.test | Customer@123 |
| Customer | priya@securebank.test | Customer@123 |
| Customer | kabir@securebank.test | Customer@123 |

## Try the main flow

1. Sign in as Aarav, open **Transfer**, send ₹500 to Priya. It moves from Pending to Success.
2. Send ₹60,000 to a beneficiary added in the last 24 hours. It is held: large (30) plus new beneficiary (20) = 50, MEDIUM.
3. Sign in as the analyst, open **Alerts**, approve it. A worker rechecks the balance and moves the money.
4. Sign in as admin, change the large-transaction amount under **Fraud rules**, and repeat.

## Tests

```bash
cd backend
mvn test                        # unit tests (JUnit 5, Mockito); no database needed
```

Integration and concurrency tests run when database credentials are set. They **drop and recreate `securebank_test`**, so use an account allowed to do that.

```bash
TEST_DB_USERNAME=root TEST_DB_PASSWORD=yourRootPassword mvn test
```

## How the modules work

| Module | What it does |
|---|---|
| `security` | JWT in HttpOnly cookie, CSRF token, rotating refresh token, rate limit |
| `service` | Business rules and ownership checks. `LedgerService` is the only code that changes balances |
| `queue` | Claims jobs from MySQL, hands them to a `BlockingQueue`, a fixed pool consumes them |
| `transaction` | One database transaction: lock, check, score, move money, complete job |
| `fraud` | One class per rule, an engine, a score calculator and the analyst workflow |
| `analytics` | SQL aggregation; React only draws |
| `audit`, `notification` | Activity trail and user messages |

### In-memory queue versus persistent queue

`ArrayBlockingQueue` is lost when the JVM stops. The `transaction_queue` table is not. A job is saved in the same database transaction as the transfer. Each claim carries a token and a lease; if the lease expires, the job is claimed again. The `BlockingQueue` alone gives no durability.

## Limitations

Demonstration project with fictional data. Rate limiting is per instance. No HTTPS setup, e-mail or OTP. Spring Boot 3.5 no longer receives open-source patches (since 30 June 2026). Do not use it with real money.

## More

- [Architecture, ER and workflow diagrams](docs/SECUREBANK_PHASE1_ARCHITECTURE.md)
- [API examples](docs/API.md)
- [Database notes](docs/PHASE2_DATABASE.md)
- Postman: `postman/SecureBank.postman_collection.json` (run requests in order; requires `COOKIE_SECURE=false`)

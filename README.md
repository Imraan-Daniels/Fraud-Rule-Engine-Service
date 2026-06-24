# Fraud Rule Engine Service

A production-grade Spring Boot microservice that processes categorised transaction events, evaluates them against a configurable set of fraud rules, and persists results for audit and review.

---

## How it works

Every transaction is scored against **5 independent rules**. Points accumulate into a total score which determines the outcome:

| Score | Risk Level | Decision |
|-------|-----------|----------|
| 0 – 50 | LOW | PASS — transaction goes through |
| 51 – 89 | MEDIUM | FLAG — held for human review |
| 90 – 170 | HIGH | BLOCK — blocked and alert raised |

### The 5 rules

| Rule | Trigger | Points |
|------|---------|--------|
| Amount | Transaction amount exceeds the category limit | +40 |
| Frequency | Customer exceeds their daily transaction limit for the category | +35 |
| Velocity | Too many transactions on the same product within a rolling time window | +40 |
| Time | Transaction falls within the suspicious time window (00:00–04:00 UTC) | +25 |
| Profile Deviation | Amount exceeds 3× the customer's personal average for this category | +30 |

All thresholds and points are **stored in the database** and configurable at runtime via the API — no code changes or restarts required.

### Behavioural whitelisting

Once a customer has 3+ days of transaction history in a category, the system builds a behavioural profile per category. If a rule fires but the behaviour is provably normal for that specific customer (e.g. they always transact at 1am), the rule's points are cancelled. This prevents legitimate heavy users from being constantly blocked.

---

## Tech stack

| Component | Technology |
|-----------|-----------|
| Language | Java 21 |
| Framework | Spring Boot 3.4.1 |
| Database | PostgreSQL 16 |
| Migrations | Flyway |
| API Docs | SpringDoc OpenAPI / Swagger UI |
| Security | Spring Security (OAuth2 / JWT ready) |
| Build | Maven |
| Containers | Docker + Docker Compose |

---

## Prerequisites

- Docker Desktop (includes Docker Compose)
- Java 21 JDK (only needed if running outside Docker)
- Maven 3.8+ (only needed if running outside Docker)

---

## Running with Docker (recommended)

This is the simplest way. Docker handles everything — compiling, packaging, and starting both the app and the database.

```bash
docker-compose up --build
```

The first run downloads dependencies and compiles the project inside Docker. Subsequent runs are faster due to layer caching.

- App: http://localhost:8081
- Swagger UI: http://localhost:8081/swagger-ui.html

To stop:
```bash
docker-compose down
```

To stop and wipe the database:
```bash
docker-compose down -v
```

---

## Running locally (IntelliJ / terminal)

### 1. Start the database

```bash
docker-compose up postgres -d
```

### 2. Run the application

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Or in IntelliJ: set the active profile to `local` in the run configuration and click Run.

- App: http://localhost:8081
- Swagger UI: http://localhost:8081/swagger-ui.html

### Database migrations

Flyway runs automatically on startup. All 8 tables are created and seeded with:
- 4 categories (Gambling, Bills, Travel, Vouchers)
- 5 products (Lotto, PayBills, Flights, OTT, Blue Label)
- Category rules for each category
- 2 test customers (customer_id 1 and 2)

---

## Running tests

```bash
./mvnw test
```

The test suite uses an in-memory H2 database — no PostgreSQL required to run tests.

---

## API Reference

### Customers

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/customers` | Register a new customer |
| GET | `/api/customers` | Get all customers |
| GET | `/api/customers/{customerId}` | Get a customer by ID |

### Transactions

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/transactions` | Submit a transaction for fraud scoring |

### Assessments (fraud results)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/assessments/{transactionId}` | Get full fraud assessment for a transaction |
| GET | `/api/assessments/user/{customerId}` | Get all assessments for a customer |
| GET | `/api/assessments/flagged?page=0&size=10` | Get all flagged/blocked transactions (paginated, latest first) |

### Rules (admin)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/rules/{categoryCode}` | View current rules for a category |
| PUT | `/api/rules/{categoryCode}` | Update rules for a category |

Category codes: `B` (Gambling), `C` (Bills), `D` (Travel), `E` (Vouchers)

Full interactive documentation available at: **http://localhost:8081/swagger-ui.html**

---

## Postman — Quick start

### Step 1: Create a customer
```
POST http://localhost:8081/api/customers
Content-Type: application/json

{
  "fullName": "Sipho Dlamini",
  "email": "sipho@test.co.za",
  "phone": "0821234567"
}
```
Note the `customerId` from the response.

### Step 2: Submit a transaction (PASS — score 0)
Small amount, normal hours, first transaction:
```
POST http://localhost:8081/api/transactions
Content-Type: application/json

{
  "customerId": 1,
  "productId": 1,
  "amount": 50.00,
  "transactionTime": "2026-06-24T10:00:00Z"
}
```

### Step 3: Submit a transaction (FLAG — score 65)
Amount above Gambling limit (+40) and suspicious time window (+25):
```
POST http://localhost:8081/api/transactions
Content-Type: application/json

{
  "customerId": 1,
  "productId": 1,
  "amount": 250.00,
  "transactionTime": "2026-06-24T02:00:00Z"
}
```

### Step 4: Get the fraud assessment
Use the `transactionId` from the POST response:
```
GET http://localhost:8081/api/assessments/1
```

### Step 5: View all flagged transactions
```
GET http://localhost:8081/api/assessments/flagged?page=0&size=10
```

### Step 6: View rules for Gambling category
```
GET http://localhost:8081/api/rules/B
```

### Step 7: Update a rule threshold at runtime (no restart needed)
```
PUT http://localhost:8081/api/rules/B
Content-Type: application/json

{
  "amountLimit": 100.00,
  "amountPoints": 40,
  "freqLimit": 5,
  "freqPoints": 35,
  "velocityLimit": 3,
  "velocityWindowMinutes": 10,
  "velocityPoints": 40,
  "timeStartHour": 0,
  "timeStartMinute": 0,
  "timeEndHour": 4,
  "timeEndMinute": 0,
  "timePoints": 25
}
```

---

## Products and categories

| Product | Category Code | Category | Amount Limit | Freq Limit | Velocity | Time Window |
|---------|--------------|----------|-------------|------------|----------|-------------|
| Lotto | B | Gambling | R200 | 5/day | 3 in 10min | 00:00–04:00 |
| PayBills | C | Bills | R5000 | 3/day | 3 in 60min | 00:00–04:00 |
| Flights | D | Travel | R3000 | 2/day | 2 in 30min | 00:00–04:00 |
| OTT | E | Vouchers | R200 | 3/day | 2 in 5min | 00:00–04:00 |
| Blue Label | E | Vouchers | R200 | 3/day | 2 in 5min | 00:00–04:00 |

---

## Database schema

8 tables in the `fraud_service` schema:

```
categories          — product groupings (B, C, D, E)
products            — transactable items mapped to categories
category_rules      — configurable fraud thresholds per category
customers           — registered customers
user_profiles       — per-customer, per-category behavioural averages
transactions        — every submitted transaction
fraud_results       — scoring outcome for every transaction
audit_log           — immutable action record for compliance
```

To reset all transaction data (keeps customers and rules):
```sql
TRUNCATE fraud_service.audit_log,
         fraud_service.fraud_results,
         fraud_service.transactions,
         fraud_service.user_profiles
RESTART IDENTITY CASCADE;
```

---

## Project structure

```
src/main/java/za/co/capitecbank/
├── api/                    REST API interfaces (Swagger annotations)
├── controller/             REST controllers
├── service/                Business logic (FraudService, UserProfileService, CustomerService)
├── scoring/                ScoringEngine + CategoryRuleSet (category-agnostic)
├── entity/                 JPA entities (one per table)
├── repository/             Spring Data JPA repositories
├── dto/                    Request and response DTOs
├── enums/                  RiskLevel, Decision
├── exception/              GlobalExceptionHandler, BusinessException
└── configuaration/         OpenApiConfig, SecurityConfig

src/main/resources/
├── db/migration/           Flyway SQL migrations (V1–V6)
├── application.yml         Base config
├── application-local.yml   Local dev config (PostgreSQL)
└── application-test.yml    Test config (H2 in-memory)

src/test/java/za/co/capitecbank/
├── scoring/                ScoringEngineTest (23 tests)
├── service/                UserProfileServiceTest, CustomerServiceTest
└── controller/             TransactionControllerTest
```

---

## Configuration

All application config for local development is in `src/main/resources/application-local.yml`.

Key settings:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/fraud_db
    username: postgres
    password: password
  jpa:
    hibernate:
      # Use 'validate' during development (Flyway owns DDL)
      # Switch to 'none' in production
      ddl-auto: validate
  flyway:
    enabled: true
    schemas: fraud_service
```

---

## Security

The service is secured with Spring Security. In the `local` profile all endpoints are open for development. In production, all endpoints require a valid JWT bearer token from a configured OAuth2 identity provider.

Set the issuer URI in `application-local.yml`:
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://your-identity-provider/issuer
```

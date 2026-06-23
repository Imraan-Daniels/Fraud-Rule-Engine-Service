# Fraud Rule Engine Service

A Spring Boot microservice that evaluates financial transactions against a configurable set of fraud detection rules and persists results for audit and review.

---

## Prerequisites

- Java 17
- Maven 3.8+
- Docker & Docker Compose

---

## Build

```bash
mvn clean package -DskipTests
```

---

## Run Locally

Start PostgreSQL first (or use `docker-compose up postgres`), then:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

The service starts on **http://localhost:8081**.  
Swagger UI: **http://localhost:8081/swagger-ui.html**

---

## Run with Docker

```bash
mvn clean package -DskipTests
docker-compose up --build
```

---

## Run Tests

```bash
# Unit tests only
mvn test

# Full build including integration
mvn verify
```

---

## API Reference

| Method | Path | Description |
|--------|------|-------------|
| POST | `/v1/fraud/evaluate` | Evaluate a transaction |
| GET | `/v1/fraud/evaluations/{transactionId}` | Get evaluation by transaction ID |
| GET | `/v1/fraud/evaluations?accountNumber=X&page=0` | Paginated evaluations by account |
| GET | `/v1/fraud/evaluations/flagged?page=0` | Paginated flagged evaluations |

---

## Postman — Example Payloads

### Scenario 1: All rules clean (no flags)

```json
POST /v1/fraud/evaluate
{
  "transactionId": "txn-clean-001",
  "accountNumber": "4001234567",
  "amount": 200,
  "currency": "ZAR",
  "category": "GROCERIES",
  "merchantName": "Woolworths",
  "timestamp": "2026-06-02T10:00:00Z",
  "latitude": -26.2041,
  "longitude": 28.0473,
  "channel": "CARD_PRESENT",
  "country": "ZA"
}
```

### Scenario 2: Amount threshold + high-risk category

```json
{
  "transactionId": "txn-amount-001",
  "accountNumber": "4001234567",
  "amount": 85000,
  "currency": "ZAR",
  "category": "GAMBLING",
  "merchantName": "BetEasy",
  "timestamp": "2026-06-02T10:00:00Z",
  "country": "ZA"
}
```

### Scenario 3: Unusual hour

```json
{
  "transactionId": "txn-hour-001",
  "accountNumber": "4001234568",
  "amount": 500,
  "currency": "ZAR",
  "category": "RETAIL",
  "timestamp": "2026-06-02T02:47:00Z",
  "country": "ZA"
}
```

### Scenario 4: Foreign transaction

```json
{
  "transactionId": "txn-foreign-001",
  "accountNumber": "4001234569",
  "amount": 1000,
  "currency": "GBP",
  "category": "RETAIL",
  "timestamp": "2026-06-02T14:00:00Z",
  "country": "GB"
}
```

### Scenario 5: All rules triggered

```json
{
  "transactionId": "txn-all-001",
  "accountNumber": "4001234570",
  "amount": 85000,
  "currency": "GBP",
  "category": "GAMBLING",
  "merchantCode": "7995",
  "merchantName": "BetEasy",
  "timestamp": "2026-06-02T02:47:00Z",
  "latitude": 51.5074,
  "longitude": -0.1278,
  "channel": "CARD_NOT_PRESENT",
  "country": "GB"
}
```

---

## Fraud Rules

| Rule | Trigger Condition | Severity | Config Key |
|------|-------------------|----------|------------|
| AmountThreshold | Amount > threshold (default R500) | HIGH | `app.fraud.rules.amount-threshold` |
| UnusualHour | Transaction between 01:00–04:00 UTC | MEDIUM | `app.fraud.rules.unusual-hour` |
| Velocity | >5 transactions in 10 minutes | HIGH | `app.fraud.rules.velocity` |
| HighRiskCategory | Category in GAMBLING, CRYPTO, ADULT | HIGH | `app.fraud.rules.high-risk-category` |
| ForeignTransaction | Country ≠ ZA | MEDIUM | `app.fraud.rules.foreign-transaction` |
| ImpossibleTravel | Speed between last tx location > 900 km/h | CRITICAL | `app.fraud.rules.impossible-travel` |

All rules can be individually disabled via `enabled: false` in configuration.

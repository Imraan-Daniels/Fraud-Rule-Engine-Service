-- ============================================================
-- V2: Fraud Scoring Schema
-- 8 tables for the category-based scoring engine.
-- Schema fraud_service already exists from V1.
-- ============================================================

CREATE TABLE fraud_service.categories (
    category_id   SERIAL       PRIMARY KEY,
    category_code VARCHAR(1)   NOT NULL UNIQUE,
    category_name VARCHAR(100) NOT NULL
);

CREATE TABLE fraud_service.products (
    product_id   SERIAL       PRIMARY KEY,
    product_name VARCHAR(100) NOT NULL,
    category_id  INTEGER      NOT NULL REFERENCES fraud_service.categories(category_id)
);

-- One rule-row per category. All 4 rule thresholds and points live here.
-- Rules are loaded at runtime; never hardcode thresholds in Java.
CREATE TABLE fraud_service.category_rules (
    rule_id                 SERIAL        PRIMARY KEY,
    category_id             INTEGER       NOT NULL UNIQUE REFERENCES fraud_service.categories(category_id),
    amount_limit            NUMERIC(15,2) NOT NULL,
    amount_points           INTEGER       NOT NULL,
    freq_limit              INTEGER       NOT NULL,
    freq_points             INTEGER       NOT NULL,
    velocity_limit          INTEGER       NOT NULL,
    velocity_window_minutes INTEGER       NOT NULL,
    velocity_points         INTEGER       NOT NULL,
    time_start              TIME          NOT NULL,
    time_end                TIME          NOT NULL,
    time_points             INTEGER       NOT NULL
);

CREATE TABLE fraud_service.customers (
    customer_id BIGSERIAL    PRIMARY KEY,
    full_name   VARCHAR(255) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    phone       VARCHAR(20),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- One profile per customer. Updated after every transaction.
CREATE TABLE fraud_service.user_profiles (
    profile_id             BIGSERIAL     PRIMARY KEY,
    customer_id            BIGINT        NOT NULL UNIQUE REFERENCES fraud_service.customers(customer_id),
    avg_transaction_amount NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    avg_daily_transactions NUMERIC(8,2)  NOT NULL DEFAULT 0.00,
    usual_hour_start       INTEGER,
    usual_hour_end         INTEGER,
    total_transactions     BIGINT        NOT NULL DEFAULT 0,
    last_updated           TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE TABLE fraud_service.transactions (
    transaction_id   BIGSERIAL     PRIMARY KEY,
    customer_id      BIGINT        NOT NULL REFERENCES fraud_service.customers(customer_id),
    product_id       INTEGER       NOT NULL REFERENCES fraud_service.products(product_id),
    amount           NUMERIC(15,2) NOT NULL,
    transaction_time TIMESTAMPTZ   NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

-- Persisted for every transaction regardless of outcome (PASS / FLAG / BLOCK).
CREATE TABLE fraud_service.fraud_results (
    result_id      BIGSERIAL    PRIMARY KEY,
    transaction_id BIGINT       NOT NULL UNIQUE REFERENCES fraud_service.transactions(transaction_id),
    total_score    INTEGER      NOT NULL,
    risk_level     VARCHAR(10)  NOT NULL,
    decision       VARCHAR(10)  NOT NULL,
    amount_fired   BOOLEAN      NOT NULL DEFAULT FALSE,
    freq_fired     BOOLEAN      NOT NULL DEFAULT FALSE,
    velocity_fired BOOLEAN      NOT NULL DEFAULT FALSE,
    time_fired     BOOLEAN      NOT NULL DEFAULT FALSE,
    profile_fired  BOOLEAN      NOT NULL DEFAULT FALSE,
    evaluated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE fraud_service.audit_log (
    log_id            BIGSERIAL   PRIMARY KEY,
    transaction_id    BIGINT      NOT NULL REFERENCES fraud_service.transactions(transaction_id),
    result_id         BIGINT      NOT NULL REFERENCES fraud_service.fraud_results(result_id),
    action_taken      VARCHAR(10) NOT NULL,
    notification_sent BOOLEAN     NOT NULL DEFAULT FALSE,
    logged_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes specified in the requirements
CREATE INDEX idx_transactions_customer_id ON fraud_service.transactions(customer_id);
CREATE INDEX idx_transactions_product_id  ON fraud_service.transactions(product_id);
CREATE INDEX idx_transactions_time        ON fraud_service.transactions(transaction_time);
CREATE INDEX idx_fraud_results_risk_level ON fraud_service.fraud_results(risk_level);
CREATE INDEX idx_fraud_results_decision   ON fraud_service.fraud_results(decision);

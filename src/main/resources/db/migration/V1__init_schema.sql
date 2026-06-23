CREATE SCHEMA IF NOT EXISTS fraud_service;

CREATE TABLE fraud_service.fraud_evaluations (
    evaluation_id   VARCHAR(36)   PRIMARY KEY,
    transaction_id  VARCHAR(100)  NOT NULL UNIQUE,
    account_number  VARCHAR(50)   NOT NULL,
    amount          BIGINT        NOT NULL,
    currency        VARCHAR(3)    NOT NULL,
    category        VARCHAR(50),
    flagged         BOOLEAN       NOT NULL,
    severity        VARCHAR(20),
    triggered_rules JSONB,
    evaluated_at    TIMESTAMPTZ   NOT NULL,
    transaction_at  TIMESTAMPTZ   NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    country         VARCHAR(10)
);

CREATE INDEX idx_fraud_evaluations_account ON fraud_service.fraud_evaluations (account_number);
CREATE INDEX idx_fraud_evaluations_flagged  ON fraud_service.fraud_evaluations (flagged);
CREATE INDEX idx_fraud_evaluations_txn_at   ON fraud_service.fraud_evaluations (transaction_at);

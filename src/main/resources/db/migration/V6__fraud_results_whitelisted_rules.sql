-- ============================================================
-- V6: Add whitelisted_rules column to fraud_results.
-- Stores which rules were triggered but cancelled by the
-- behavioural whitelist for this transaction.
-- ============================================================

ALTER TABLE fraud_service.fraud_results
    ADD COLUMN whitelisted_rules TEXT[] NOT NULL DEFAULT '{}';

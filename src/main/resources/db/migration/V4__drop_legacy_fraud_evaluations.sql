-- ============================================================
-- V4: Drop the legacy fraud_evaluations table.
-- The new scoring system (V2/V3) replaces it entirely.
-- ============================================================

DROP TABLE IF EXISTS fraud_service.fraud_evaluations;

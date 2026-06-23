-- ============================================================
-- V5: Redesign user_profiles to track behaviour per category.
-- One row per customer + category combination instead of one
-- row per customer. This allows the whitelist and deviation
-- rules to compare against category-specific averages.
-- ============================================================

-- Drop the old single-profile-per-customer table
DROP TABLE IF EXISTS fraud_service.user_profiles;

-- Recreate with category_id added
CREATE TABLE fraud_service.user_profiles (
    profile_id             BIGSERIAL     PRIMARY KEY,
    customer_id            BIGINT        NOT NULL REFERENCES fraud_service.customers(customer_id),
    category_id            INTEGER       NOT NULL REFERENCES fraud_service.categories(category_id),
    avg_transaction_amount NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    avg_daily_transactions NUMERIC(8,2)  NOT NULL DEFAULT 0.00,
    usual_hour_start       INTEGER,
    usual_hour_end         INTEGER,
    total_transactions     BIGINT        NOT NULL DEFAULT 0,
    last_updated           TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    -- One profile row per customer per category
    CONSTRAINT uq_user_profiles_customer_category UNIQUE (customer_id, category_id)
);

-- Re-seed profiles for the 2 test customers across all 4 categories
INSERT INTO fraud_service.user_profiles
    (customer_id, category_id, avg_transaction_amount, avg_daily_transactions,
     usual_hour_start, usual_hour_end, total_transactions, last_updated)
SELECT
    c.customer_id,
    cat.category_id,
    0.00, 0.00, NULL, NULL, 0, NOW()
FROM fraud_service.customers c
CROSS JOIN fraud_service.categories cat
WHERE c.email IN ('sipho.dlamini@test.co.za', 'naledi.mokoena@test.co.za');

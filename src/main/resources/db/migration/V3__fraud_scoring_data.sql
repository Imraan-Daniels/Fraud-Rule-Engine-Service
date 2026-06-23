-- ============================================================
-- V3: Seed data — categories, products, rules, test customers
-- ============================================================

-- Categories (spec uses codes B, C, D, E — A is reserved)
INSERT INTO fraud_service.categories (category_code, category_name) VALUES
    ('B', 'Gambling'),
    ('C', 'Bills'),
    ('D', 'Travel'),
    ('E', 'Vouchers');

-- Products mapped to categories
INSERT INTO fraud_service.products (product_name, category_id)
SELECT 'Lotto',      category_id FROM fraud_service.categories WHERE category_code = 'B';
INSERT INTO fraud_service.products (product_name, category_id)
SELECT 'PayBills',   category_id FROM fraud_service.categories WHERE category_code = 'C';
INSERT INTO fraud_service.products (product_name, category_id)
SELECT 'Flights',    category_id FROM fraud_service.categories WHERE category_code = 'D';
INSERT INTO fraud_service.products (product_name, category_id)
SELECT 'OTT',        category_id FROM fraud_service.categories WHERE category_code = 'E';
INSERT INTO fraud_service.products (product_name, category_id)
SELECT 'Blue Label', category_id FROM fraud_service.categories WHERE category_code = 'E';

-- Category rules (all thresholds and points per spec, Section 3)
-- B · Gambling: amount > R200 +40, freq > 5/day +35, velocity 3 in 10min +40, time 00:00-04:00 +25
INSERT INTO fraud_service.category_rules
    (category_id, amount_limit, amount_points, freq_limit, freq_points,
     velocity_limit, velocity_window_minutes, velocity_points, time_start, time_end, time_points)
SELECT category_id, 200.00, 40, 5, 35, 3, 10, 40, '00:00', '04:00', 25
FROM fraud_service.categories WHERE category_code = 'B';

-- C · Bills: amount > R5000 +40, freq > 3/day +35, velocity 3 in 60min +40, time 00:00-04:00 +25
INSERT INTO fraud_service.category_rules
    (category_id, amount_limit, amount_points, freq_limit, freq_points,
     velocity_limit, velocity_window_minutes, velocity_points, time_start, time_end, time_points)
SELECT category_id, 5000.00, 40, 3, 35, 3, 60, 40, '00:00', '04:00', 25
FROM fraud_service.categories WHERE category_code = 'C';

-- D · Travel: amount > R3000 +40, freq > 2/day +35, velocity 2 in 30min +40, time 00:00-04:00 +25
INSERT INTO fraud_service.category_rules
    (category_id, amount_limit, amount_points, freq_limit, freq_points,
     velocity_limit, velocity_window_minutes, velocity_points, time_start, time_end, time_points)
SELECT category_id, 3000.00, 40, 2, 35, 2, 30, 40, '00:00', '04:00', 25
FROM fraud_service.categories WHERE category_code = 'D';

-- E · Vouchers: amount > R200 +40, freq > 3/day +35, velocity 2 in 5min +40, time 00:00-04:00 +25
INSERT INTO fraud_service.category_rules
    (category_id, amount_limit, amount_points, freq_limit, freq_points,
     velocity_limit, velocity_window_minutes, velocity_points, time_start, time_end, time_points)
SELECT category_id, 200.00, 40, 3, 35, 2, 5, 40, '00:00', '04:00', 25
FROM fraud_service.categories WHERE category_code = 'E';

-- Test customers
INSERT INTO fraud_service.customers (full_name, email, phone) VALUES
    ('Sipho Dlamini', 'sipho.dlamini@test.co.za', '0821234567'),
    ('Naledi Mokoena', 'naledi.mokoena@test.co.za', '0837654321');

-- Starter user profiles (zero history — will be updated on first transaction)
INSERT INTO fraud_service.user_profiles (customer_id, avg_transaction_amount, avg_daily_transactions,
    usual_hour_start, usual_hour_end, total_transactions, last_updated)
SELECT customer_id, 0.00, 0.00, 8, 18, 0, NOW()
FROM fraud_service.customers WHERE email IN ('sipho.dlamini@test.co.za', 'naledi.mokoena@test.co.za');

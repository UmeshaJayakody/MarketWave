-- Starting prices. Categories: 1 cars, 2 SUVs, 3 vans, 4 pickups, 5 motorcycles,
-- 6 three-wheelers, 7 lorries, 8 buses (listing-service's taxonomy). Admins change them later.
INSERT INTO pricing_rules (id, country, category_id, effective_from, free_ads_per_month, slot_price, currency, created_at, updated_at)
SELECT gen_random_uuid(), country, category_id, DATE '2026-01-01', free_ads, price, currency, now(), now()
FROM (VALUES
    ('LK', NULL, 3,  1500.00, 'LKR'),
    ('LK', 5,    5,   500.00, 'LKR'),
    ('LK', 6,    5,   500.00, 'LKR'),
    ('LK', 7,    2,  2500.00, 'LKR'),
    ('LK', 8,    2,  2500.00, 'LKR'),
    ('IN', NULL, 3,   299.00, 'INR'),
    ('IN', 5,    5,    99.00, 'INR'),
    ('AE', NULL, 2,    35.00, 'AED'),
    ('AU', NULL, 2,    12.00, 'AUD'),
    ('GB', NULL, 2,     7.00, 'GBP'),
    ('US', NULL, 2,     9.00, 'USD')
) AS rules (country, category_id, free_ads, price, currency);

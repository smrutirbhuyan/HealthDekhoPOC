INSERT INTO insurance_product
    (product_code, policy_name, policy_type, term_months, premium_frequency, premium_amount,
     sum_insured, min_entry_age, max_entry_age, active)
VALUES
    ('HD-TERM-001', 'HealthDekho Secure Term', 'TERM', 240, 'MONTHLY', 1250.00, 5000000.00, 18, 60, TRUE),
    ('HD-HEALTH-001', 'HealthDekho Family Health', 'HEALTH', 12, 'YEARLY', 18000.00, 1000000.00, 18, 65, TRUE),
    ('HD-SAV-001', 'HealthDekho Smart Savings', 'SAVINGS', 120, 'QUARTERLY', 7500.00, 1500000.00, 21, 55, TRUE),

    ('HD-TERM-002', 'HealthDekho Premium Term', 'TERM', 300, 'MONTHLY', 1950.00, 10000000.00, 18, 65, TRUE),
    ('HD-TERM-003', 'HealthDekho Life Shield', 'TERM', 180, 'YEARLY', 12000.00, 3000000.00, 21, 55, TRUE),

    ('HD-HEALTH-002', 'HealthDekho Senior Care', 'HEALTH', 12, 'YEARLY', 25000.00, 500000.00, 45, 75, TRUE),
    ('HD-HEALTH-003', 'HealthDekho Individual Health', 'HEALTH', 12, 'YEARLY', 15000.00, 750000.00, 18, 60, TRUE),
    ('HD-HEALTH-004', 'HealthDekho Critical Care', 'HEALTH', 12, 'YEARLY', 22000.00, 2000000.00, 25, 65, TRUE),

    ('HD-SAV-002', 'HealthDekho Child Future Plan', 'SAVINGS', 180, 'MONTHLY', 3500.00, 1000000.00, 25, 50, TRUE),
    ('HD-SAV-003', 'HealthDekho Wealth Builder', 'SAVINGS', 240, 'QUARTERLY', 10000.00, 2500000.00, 21, 55, TRUE),
    ('HD-SAV-004', 'HealthDekho Retirement Plus', 'SAVINGS', 300, 'YEARLY', 50000.00, 5000000.00, 30, 60, TRUE),

    ('HD-TERM-004', 'HealthDekho Family Protector', 'TERM', 240, 'YEARLY', 18000.00, 7500000.00, 25, 60, TRUE),
    ('HD-HEALTH-005', 'HealthDekho Women Care', 'HEALTH', 12, 'YEARLY', 17000.00, 1500000.00, 18, 65, TRUE),
    ('HD-SAV-005', 'HealthDekho Dream Builder', 'SAVINGS', 180, 'MONTHLY', 4000.00, 1200000.00, 21, 55, TRUE)
ON CONFLICT (product_code) DO NOTHING;

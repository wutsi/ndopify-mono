INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, active) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', true),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', true);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (90, 2, 900);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (90, 2, 900, 2370201);

-- To remind: c-1 (end in 20 days, 6-month term), c-7 (tenant 2, end in 20 days),
--   c-8 (end in 23 days, 28-day term from 5 days ago: reminder at the term start),
--   c-9 (end in 20 days, renewed 160 days ago and already reminded for that earlier end date: reminded again for the
--   new term)
-- To skip: c-2 (end in 45 days: not due), c-3 (end in 20 days, already reminded for this end date),
--   c-4 (auto-renewal off), c-5 (mandate CLOSED), c-6 (mandate CANCELLED),
--   c-10 (no positive duration: never renews, so never reminded)
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, valid_from, valid_until, renewal_reminder_for, created_at, signed_at) VALUES
    ('c-1', 1, 'MNDT-2025-000001', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-2', 1, 'MNDT-2025-000002', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 5 MONTH, UTC_TIMESTAMP() + INTERVAL 45 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 MONTH),
    ('c-3', 1, 'MNDT-2025-000003', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, UTC_TIMESTAMP() + INTERVAL 20 DAY, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-4', 1, 'MNDT-2025-000004', 'SEARCH', 'SIGNED', 6, false, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-5', 1, 'MNDT-2025-000005', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-6', 1, 'MNDT-2025-000006', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-7', 2, 'MNDT-2025-000007', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-8', 1, 'MNDT-2025-000008', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 5 DAY, UTC_TIMESTAMP() + INTERVAL 23 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 DAY),
    ('c-9', 1, 'MNDT-2025-000009', 'SEARCH', 'SIGNED', 6, true, UTC_TIMESTAMP() - INTERVAL 10 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, UTC_TIMESTAMP() - INTERVAL 160 DAY, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 MONTH),
    ('c-10', 1, 'MNDT-2025-000010', 'SEARCH', 'SIGNED', 0, true, UTC_TIMESTAMP() - INTERVAL 10 MONTH, UTC_TIMESTAMP() + INTERVAL 20 DAY, null, '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 MONTH);

INSERT INTO T_CONTRACT_RENEWAL(id, tenant_id, contract_id, renewed_at, valid_until) VALUES
    ('cr-1', 1, 'c-9', UTC_TIMESTAMP() - INTERVAL 160 DAY, UTC_TIMESTAMP() + INTERVAL 20 DAY);

INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
    (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
    (4, 1, 10, 20, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
    (5, 1, 10, 20, 'c-5', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
    (6, 1, 10, 20, 'c-6', 'CANCELLED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
    (7, 2, 90, 90, 'c-7', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-06-01 00:00:00', '2025-06-01 00:00:00', '2025-06-01 00:00:00', null),
    (8, 1, 10, 20, 'c-8', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 5 DAY, null);

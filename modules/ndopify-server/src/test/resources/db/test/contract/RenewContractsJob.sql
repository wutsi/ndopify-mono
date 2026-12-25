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

-- To renew: c-1 (one 6-month term due, mandate APPROVED), c-2 (lease, no mandate, two 3-month terms due),
--   c-4 (tenant 2, one 6-month term due)
-- To skip: c-3 (auto-renewal off: the expiry job expires it), c-5 (mandate CLOSED: expires at its end date),
--   c-6 (not due yet), c-7 (CANCELLED: never renews)
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, content_url, content_hash, signed_content_url, signed_content_hash, valid_from, valid_until, created_at, signed_at) VALUES
    ('c-1', 1, 'MNDT-2025-000001', 'SEARCH', 'SIGNED', 6, true, 'https://s.com/c-1.html', 'hash-c-1', 'https://s.com/c-1.pdf', 'signed-hash-c-1', UTC_TIMESTAMP() - INTERVAL 6 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 6 MONTH),
    ('c-2', 1, 'BAIL-2025-000002', 'LEASE_AGREEMENT', 'SIGNED', 3, true, 'https://s.com/c-2.html', 'hash-c-2', 'https://s.com/c-2.pdf', 'signed-hash-c-2', UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 4 MONTH, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
    ('c-3', 1, 'MNDT-2025-000003', 'SEARCH', 'SIGNED', 6, false, null, null, null, null, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
    ('c-4', 2, 'MNDT-2025-000004', 'SEARCH', 'SIGNED', 6, true, 'https://s.com/c-4.html', 'hash-c-4', 'https://s.com/c-4.pdf', 'signed-hash-c-4', UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
    ('c-5', 1, 'MNDT-2025-000005', 'SEARCH', 'SIGNED', 6, true, null, null, null, null, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH),
    ('c-6', 1, 'MNDT-2025-000006', 'SEARCH', 'SIGNED', 6, true, null, null, null, null, '2026-01-01 00:00:00', '2099-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    ('c-7', 1, 'MNDT-2025-000007', 'SEARCH', 'CANCELLED', 6, true, null, null, null, null, UTC_TIMESTAMP() - INTERVAL 7 MONTH, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 7 MONTH);

INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
    (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null),
    (3, 1, 10, 20, 'c-3', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null),
    (5, 1, 10, 20, 'c-5', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 10 DAY),
    (6, 1, 10, 20, 'c-6', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00', null),
    (4, 2, 90, 90, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2025-04-01 00:00:00', '2025-04-01 00:00:00', '2025-04-01 00:00:00', null);

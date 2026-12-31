-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, currency_symbol) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 100: the customer (user 13)   200: agent 20 (user 11, the caller)   300: agent 30 (user 12, another agent)
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'customer@gmail.com', 'Customer', 'One'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@gmail.com', false, '2024-06-10 00:00:00'),
    (13, 'customer@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false),
    (13, 1, 13, 100, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201);

-- The share exists only on a LISTING mandate (#525): every offer row below is one, 8 and 12 stay SEARCH
-- 1: a sale, with a 5 % contract   2: a rental over 12 months, with an 8.33 % contract
-- 3: a closed sale, at a final price of 30M   4: a rental without a lease term   5: no contract yet
-- 6: a zero share   7: waiting for approval, its contract out for signature   8: another agent's
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, commission_rate,
    commission_rate_percent, signature_requested_at, signature_deadline
) VALUES
    ('c-1', 1, 'MNDT-2026-000001', 'SALE_LISTING', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/1.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-2', 1, 'MNDT-2026-000002', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/2.html', NULL, 12, 8, 8.33, NULL, NULL),
    ('c-3', 1, 'MNDT-2026-000003', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/3.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-4', 1, 'MNDT-2026-000004', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/4.html', NULL, 12, 8, 8.33, NULL, NULL),
    ('c-6', 1, 'MNDT-2026-000006', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/6.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-7', 1, 'MNDT-2026-000007', 'SALE_LISTING', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/7.html', 'hash-7', 6, 5, 5.00,
     '2024-06-11 00:00:00', '2024-06-18 00:00:00');

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, lease_term, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'c-1', 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (2, 1, 10, 20, 'c-2', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 100000, 'MONTHLY', 'XAF', 12, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (3, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 30000000, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (4, 1, 10, 20, 'c-4', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 100000, 'MONTHLY', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (5, 1, 10, 20, NULL, 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (6, 1, 10, 20, 'c-6', 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 0, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (7, 1, 10, 20, 'c-7', 'PENDING_APPROVAL', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (8, 1, 10, 30, NULL, 'ASSIGNED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- 9: stored without co_brokerage_rate, so the column's NOT NULL DEFAULT 50 applies
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, created_at, modified_at
) VALUES
    (9, 1, 10, 20, 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- 12: a SEARCH mandate: the co-brokerage share has no effect there (#525)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, co_brokerage_rate, version, created_at, modified_at
) VALUES
    (12, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 50, 0,
     '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- #942: a CLOSED listing mandate reads its recorded Co-brokerage share. 3: co-brokered, recorded share 750 000 on 30M;
-- 10: closed before the record existed (no record); 11: a same-Agent close (recorded without a share, configured share 40)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (10, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 30000000, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 30000000, 40, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term,
    currency_code, commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 3, 20, 'SALE', '2024-06-10 00:00:00', 5.00, 30000000, NULL, 'XAF', 1500000, 50, 750000, 750000),
    (1, 11, 20, 'SALE', '2024-06-10 00:00:00', 5.00, 30000000, NULL, 'XAF', 1500000, NULL, NULL, 1500000);

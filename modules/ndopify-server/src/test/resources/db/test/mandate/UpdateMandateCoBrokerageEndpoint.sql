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

-- 1: a sale with a 5 % contract   3: closed   7: waiting for approval, its contract out for signature
-- 8: another agent's (SEARCH, for the 403-before-400 order)   9: a cancelled listing
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, commission_rate,
    commission_rate_percent, signature_requested_at, signature_deadline
) VALUES
    ('c-1', 1, 'MNDT-2026-000001', 'SALE_LISTING', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/1.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-3', 1, 'MNDT-2026-000003', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/3.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-7', 1, 'MNDT-2026-000007', 'SALE_LISTING', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/7.html', 'hash-7', 6, 5, 5.00,
     '2024-06-11 00:00:00', '2024-06-18 00:00:00');

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'c-1', 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (3, 1, 10, 20, 'c-3', 'CLOSED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 30000000, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (7, 1, 10, 20, 'c-7', 'PENDING_APPROVAL', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (8, 1, 10, 30, NULL, 'ASSIGNED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (9, 1, 10, 20, NULL, 'CANCELLED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- #440: 10 is a published listing's mandate (frozen share), 11 one whose listing is still a draft (editable)
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, commission_rate,
    commission_rate_percent, signature_requested_at, signature_deadline
) VALUES
    ('c-10', 1, 'MNDT-2026-000010', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/10.html', NULL, 6, 5, 5.00, NULL, NULL),
    ('c-11', 1, 'MNDT-2026-000011', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/11.html', NULL, 6, 5, 5.00, NULL, NULL);

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (10, 1, 10, 20, 'c-10', 'APPROVED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 10, 20, 'c-11', 'APPROVED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, price,
    currency_code, price_periodicity_type, created_at, modified_at, published_at, ownership_verified
) VALUES
    (1000, 1, 0, 10, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2370201, 25000000, 'XAF', 'NONE', '2024-06-10 00:00:00', '2024-06-10 00:00:00', '2024-06-11 00:00:00', true),
    (1001, 1, 0, 11, 20, 'RESIDENTIAL', 'SALE', 'DRAFT', 2370201, 25000000, 'XAF', 'NONE', '2024-06-10 00:00:00', '2024-06-10 00:00:00', NULL, false);

-- 12: a CANCELLED SEARCH mandate: the type wins over the closed status (#525)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, co_brokerage_rate, version, created_at, modified_at
) VALUES
    (12, 1, 10, 20, 'CANCELLED', 'SEARCH', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 50, 0,
     '2024-06-10 00:00:00', '2024-06-10 00:00:00');

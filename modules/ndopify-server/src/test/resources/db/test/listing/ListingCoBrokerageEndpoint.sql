-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, currency_symbol) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 100: the customer   200: the listing's agent (user 11, the caller)   300: another agent (user 12)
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

-- 1: a sale with a 5 % contract   2: a rental over 12 months with an 8.33 % contract   3: a rental without a lease term
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, duration_months, commission_rate, commission_rate_percent
) VALUES
    ('c-1', 1, 'MNDT-2026-000001', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/1.html', 6, 5, 5.00),
    ('c-2', 1, 'MNDT-2026-000002', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/2.html', 12, 8, 8.33),
    ('c-3', 1, 'MNDT-2026-000003', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/3.html', 12, 8, 8.33);

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, lease_term, final_price, co_brokerage_rate, version,
    created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'c-1', 'APPROVED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (2, 1, 10, 20, 'c-2', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 100000, 'MONTHLY', 'XAF', 12, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (3, 1, 10, 20, 'c-3', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 100000, 'MONTHLY', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (4, 1, 10, 30, NULL, 'ASSIGNED', 'LISTING', 'SALE', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL, NULL, 50, 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- 1: PUBLISHED sale   2: PUBLISHED rental   3: PUBLISHED rental without a lease term   4: another agent's DRAFT, of mandate 4
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, listing_type, status, city_id, property_type, rooms,
    price, currency_code, price_periodicity_type, lease_term, created_at, modified_at
) VALUES
    (1, 1, 0, 1, 20, 'SALE', 'PUBLISHED', 2370201, 'APARTMENT', 2, 25000000, 'XAF', 'NONE', NULL, '2024-06-11 00:00:00', '2024-06-11 00:00:00'),
    (2, 1, 0, 2, 20, 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 2, 100000, 'XAF', 'MONTHLY', 12, '2024-06-11 00:00:00', '2024-06-11 00:00:00'),
    (3, 1, 0, 3, 20, 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 2, 100000, 'XAF', 'MONTHLY', NULL, '2024-06-11 00:00:00', '2024-06-11 00:00:00'),
    (4, 1, 0, 4, 30, 'SALE', 'DRAFT', 2370201, 'APARTMENT', 2, 25000000, 'XAF', 'NONE', NULL, '2024-06-11 00:00:00', '2024-06-11 00:00:00');

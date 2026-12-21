-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, currency_symbol) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 100: the customer (user 13)   200: agent 20 (user 11, the caller)   300: agent 30 (user 12, another agent)
-- 900: another tenant
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'customer@gmail.com', 'Customer', 'One'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@gmail.com', false, '2024-06-10 00:00:00'),
    (13, 'customer@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false),
    (13, 1, 13, 100, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (90, 2, 900);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201);

-- 1: an APPROVED SEARCH mandate   2: a LISTING mandate with a DRAFT listing
-- 3: a LISTING mandate with a PUBLISHED listing and a 5 000 XAF fee
-- 4: a LISTING mandate with no listing   5: CLOSED   6: CANCELLED   7: another agent's   9: another tenant's
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, visit_fee_amount, visit_fee_currency, version,
    created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 0, '', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (2, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 0, '', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (3, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 5000, 'XAF', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (4, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 0, '', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (5, 1, 10, 20, 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 3000, 'XAF', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (6, 1, 10, 20, 'CANCELLED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 3000, 'XAF', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (7, 1, 10, 30, 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 0, '', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (9, 2, 90, null, 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 0, '', 0, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, price,
    currency_code, price_periodicity_type, created_at, modified_at, published_at, ownership_verified
) VALUES
    (1000, 1, 0, 2, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370201, 150000, 'XAF', 'MONTHLY', '2024-06-10 00:00:00', '2024-06-10 00:00:00', NULL, false),
    (1001, 1, 0, 3, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 150000, 'XAF', 'MONTHLY', '2024-06-10 00:00:00', '2024-06-10 00:00:00', '2024-06-11 00:00:00', true);

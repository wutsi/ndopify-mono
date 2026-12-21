-- #835 backfill fixture: contracts carry the fee, mandates and visits are blank (except mandate 5, already set).
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'customer@gmail.com', 'Customer', 'One'),
    (200, 1, 'agent@gmail.com', 'Agent', 'One');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201);

INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, visit_fee_amount, visit_fee_currency, created_at) VALUES
    ('c-1', 1, 'MNDT-2024-000001', 'SEARCH', 'SIGNED', 6, 5000, '', '2024-05-20 00:00:00'),
    ('c-2', 1, 'MNDT-2024-000002', 'SEARCH', 'SIGNED', 6, 3000, 'XAF', '2024-05-20 00:00:00'),
    ('c-3', 1, 'MNDT-2024-000003', 'SEARCH', 'SIGNED', 6, 0, '', '2024-05-20 00:00:00'),
    ('c-4', 1, 'MNDT-2024-000004', 'SEARCH', 'SIGNED', 6, 5000, 'XAF', '2024-05-20 00:00:00');

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type,
    price, price_periodicity_type, currency_code, visit_fee_amount, visit_fee_currency, created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 0, '', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (2, 1, 10, 20, 'c-2', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 0, '', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (3, 1, 10, 20, 'c-3', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 0, '', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (4, 1, 10, 20, NULL, 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 0, '', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (5, 1, 10, 20, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 7000, 'XAF', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 10, 20, NULL, 'APPROVED', 'LISTING', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', 0, '', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id,
    property_type, rooms, price, currency_code, price_periodicity_type, title
) VALUES
    (101, 1, 11, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Listing');

INSERT INTO T_MATCH(
    id, tenant_id, mandate_id, listing_id, agent_id, status, score, listing_price,
    neighborhood_score, price_score, rooms_score, amenities_score, availability_score, furniture_score,
    created_at, modified_at
) VALUES
    (1, 1, 1, 101, 20, 'ACCEPTED', 0.9, 150000, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, '2026-10-01 10:00:00', '2026-10-01 10:00:00');

INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type,
    requested_at, scheduled_at, code, created_at, visit_fee_amount, visit_fee_currency
) VALUES
    (1, 1, 1, 1, 101, 20, 10, 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-01 10:00:00', '1234', '2026-10-01 10:00:00', 0, '');

-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

-- Cities and neighborhoods referenced by the agents and mandates (T_AGENT, T_MANDATE and their neighborhoods)
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (2220957, NULL, 'CITY', 'CM', 'Douala', 'Douala'),
    (1514, NULL, 'CITY', 'CA', 'Montreal', 'Montreal'),
    (111, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos'),
    (222, 2370201, 'NEIGHBORHOOD', 'CM', 'Mvan', 'Mvan'),
    (333, 2370201, 'NEIGHBORHOOD', 'CM', 'Nlongkak', 'Nlongkak'),
    (444, 2370201, 'NEIGHBORHOOD', 'CM', 'Essos', 'Essos'),
    (555, 2370201, 'NEIGHBORHOOD', 'CM', 'Biyem-Assi', 'Biyem-Assi'),
    (666, 2370201, 'NEIGHBORHOOD', 'CM', 'Mendong', 'Mendong');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (101, 1, 'sam.sung@gmail.com', 'Sam', 'Sung'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

-- Users 13 and 14: the customers 10 (mandate 1's) and 11
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (13, 'ray.sponsible@gmail.com', false, '2024-06-10 00:00:00'),
    (14, 'sam.sung@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (13, 1, 13, 100, false),
    (14, 1, 14, 101, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (11, 1, 101),
    (90, 2, 900);

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, property_category, status, mandate_type, listing_type, city_id, property_type,
    furniture_type, rooms, parkings, area,
    water_meter, dedicated_water_meter, water_tank, water_well,
    electricity_meter, dedicated_electricity_meter, generator_set, solar_panel,
    road_paved, track_accessible_by_car, track_inaccessible_by_car,
    secured_fenced, security_guard, video_surveillance,
    price, price_periodicity_type, currency_code, visit_fee_amount, visit_fee_currency, security_deposit, advance_rent, lease_term, notice_period, moving_period, available_from,
    preferred_contact_period, comments, created_at, modified_at
) VALUES
    (1, 1, 10, null, 'RESIDENTIAL', 'PENDING_ASSIGNMENT', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT',
     'UNFURNISHED', '2', '1', 75,
     true, true, true, true,
     true, false, true, true,
     false, true, false,
     true, true, true,
     150000, 'MONTHLY', 'XAF', 5000, 'XAF', 2, 3, 12, 1, 'WITHIN_3_MONTHS', '2026-11-03',
     'MORNING', 'Close to the market', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (2, 2, 90, null, 'RESIDENTIAL', 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT',
     null, null, null, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     100000, 'MONTHLY', 'XAF', 0, '', null, null, null, null, 'UNKNOWN', null,
     null, null, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_MANDATE_NEIGHBORHOOD(mandate_id, neighborhood_id) VALUES
    (1, 111),
    (1, 222);

-- The signed contract of mandate 1; the per-visit fee lives on the mandate (#835)
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, created_at)
VALUES ('c-1', 1, 'MNDT-2024-000001', 'SEARCH', 'SIGNED', 6, '2024-05-20 00:00:00');

UPDATE T_MANDATE SET contract_id = 'c-1' WHERE id = 1;

-- The nationality's readers. Users 15 and 16: agents 20 and 30. Customer 10 (user 13) is French on mandate 3, assigned
-- to agent 20 and offered to agent 30 (PENDING); Cameroonian (the tenant's country) on mandate 4. Mandate 1 has none.
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe');
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (15, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (16, 'john.doe@gmail.com', false, '2024-06-10 00:00:00');
INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (15, 1, 15, 200, false),
    (16, 1, 16, 300, false);
INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201);
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, nationality, created_at, modified_at
) VALUES
    (3, 1, 10, 20, 'ASSIGNED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 'FR', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (4, 1, 10, 20, 'ASSIGNED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 'CM', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- 5: a deal closed on offer 8007 (agent 20's), the legacy match column left empty
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id,
    price, price_periodicity_type, currency_code, final_price, deal_offer_id, closed_at, created_at, modified_at
) VALUES
    (5, 1, 10, 20, 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 150000, 'MONTHLY', 'XAF', 245000, 8007,
     '2026-12-01 00:00:00', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

-- #942: mandate 5's recorded Earned commission (the co-brokered rental: 245 000 x 12 at 8.33 %, 50 % share)
INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term,
    currency_code, commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 5, 20, 'RENTAL', '2026-12-01 00:00:00', 8.33, 2940000, 12, 'XAF', 245000, 50, 123000, 368000);

INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, score, created_at, modified_at, expires_at) VALUES
    (3, 1, 3, 30, 'PENDING', 0.8, '2024-06-10 00:00:00', '2024-06-10 00:00:00', '2099-01-01 00:00:00');

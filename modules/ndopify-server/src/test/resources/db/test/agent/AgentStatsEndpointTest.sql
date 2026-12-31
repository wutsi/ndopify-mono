-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (1001, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos');

-- 100: customer   200: agent 20 (user 11, the caller)   300: agent 30 (user 12)
-- 400: agent 40 (visits-only active Location)   900/901: tenant 2
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'customer@example.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
    (400, 1, 'agent40@example.com', 'Agent', 'Forty'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant'),
    (901, 2, 'tenant.customer@example.com', 'Tenant', 'Customer');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (90, 2, 901);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201),
    (40, 1, 400, 2370201),
    (90, 2, 900, 2370201);

-- Rental mandates 101..109 (109 has an UNKNOWN listing type, ignored by the read).
-- Sale mandates 201..207. Each mandate carries the current status the read buckets it in and its final_price
-- (108 is a legacy closed rental with a NULL final_price; 109 is ignored by listing type).
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, final_price
) VALUES
    (101, 1, 10, 20, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 300000),
    (102, 1, 10, 20, 'ASSIGNED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (103, 1, 10, 20, 'CANCELLED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (104, 1, 10, 20, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (105, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (106, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (107, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (108, 1, 10, 20, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (109, 1, 10, 20, 'CLOSED', 'SEARCH', 'UNKNOWN', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 999999),
    (201, 1, 10, 20, 'CLOSED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 32000000),
    (202, 1, 10, 20, 'ASSIGNED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL),
    (203, 1, 10, 20, 'CANCELLED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL),
    (204, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL),
    (205, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL),
    (206, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', NULL),
    (207, 1, 10, 20, 'CLOSED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 25000000, 'NONE', 'XAF', 23000000),
    (991, 2, 90, 90, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL),
    (992, 2, 90, 90, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NULL);

-- Offers answered inside the trailing 12 months (modified_at) except 8 and 27 (13 months ago).
-- 7 and 26 are PENDING and excluded. 31 (agent 30, same tenant), 91 (tenant 2) point at mandate 101: neither counts for agent 20.
INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, score, created_at, modified_at, expires_at) VALUES
    (1, 1, 101, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (2, 1, 102, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (3, 1, 103, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (4, 1, 104, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (5, 1, 105, 20, 'DECLINED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (6, 1, 106, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (7, 1, 107, 20, 'PENDING', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (8, 1, 108, 20, 'ACCEPTED', 0.8, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), '2099-01-01 00:00:00'),
    (9, 1, 109, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (21, 1, 201, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (22, 1, 202, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (23, 1, 203, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (24, 1, 204, 20, 'DECLINED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (25, 1, 205, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (26, 1, 206, 20, 'PENDING', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (27, 1, 207, 20, 'ACCEPTED', 0.8, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), '2099-01-01 00:00:00'),
    (31, 1, 101, 30, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (91, 2, 101, 90, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (92, 2, 101, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (93, 1, 991, 20, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, rooms, price, currency_code, price_periodicity_type, title
) VALUES
    (101, 1, 101, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Rental apartment'),
    (199, 1, 109, 20, 'RESIDENTIAL', 'UNKNOWN', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Unknown type'),
    (201, 1, 201, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 25000000, 'XAF', 'NONE', 'Sale apartment'),
    (991, 2, 991, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other tenant rental'),
    (992, 2, 992, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other tenant visit listing');

-- Visits 1..7 cover every status inside the window; 8 is an old completed visit; 11 is an unknown listing type.
-- 12 (agent 30, same tenant) and 13 (tenant 2) point at listing 101 / mandate 101 and must not count for agent 20.
-- 16 is agent 40's completed visit on listing 101: an active Location type with zero closed mandates.
INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status) VALUES
    (101, 1, 101, 101, 20, 'ACCEPTED'),
    (109, 1, 109, 199, 20, 'ACCEPTED'),
    (201, 1, 201, 201, 20, 'ACCEPTED'),
    (401, 1, 102, 101, 40, 'ACCEPTED'),
    (901, 2, 101, 201, 90, 'ACCEPTED'),
    (991, 2, 991, 991, 90, 'ACCEPTED'),
    (992, 2, 992, 992, 90, 'ACCEPTED');

INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type,
    requested_at, scheduled_at, created_at
) VALUES
    (1, 1, 101, 101, 101, 20, 10, 'REQUESTED', 'ON_SITE', NOW(), NULL, NOW()),
    (2, 1, 101, 101, 101, 20, 10, 'CONFIRMED', 'ON_SITE', NOW(), '2099-01-01 09:00:00', NOW()),
    (3, 1, 101, 101, 101, 20, 10, 'CHECKED_IN', 'ON_SITE', NOW(), '2099-01-01 09:00:00', NOW()),
    (4, 1, 101, 101, 101, 20, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (5, 1, 101, 101, 101, 20, 10, 'CANCELLED', 'ON_SITE', NOW(), NULL, NOW()),
    (6, 1, 101, 101, 101, 20, 10, 'EXPIRED', 'ON_SITE', NOW(), NULL, NOW()),
    (7, 1, 101, 101, 101, 20, 10, 'NO_SHOW', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (8, 1, 101, 101, 101, 20, 10, 'COMPLETED', 'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH)),
    (9, 1, 201, 201, 201, 20, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (10, 1, 201, 201, 201, 20, 10, 'CONFIRMED', 'ON_SITE', NOW(), '2099-01-01 09:00:00', NOW()),
    (11, 1, 109, 109, 199, 20, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (12, 1, 101, 101, 101, 30, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (13, 2, 901, 101, 101, 90, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (14, 2, 101, 101, 101, 20, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (15, 1, 992, 992, 992, 20, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW()),
    (16, 1, 401, 102, 101, 40, 10, 'COMPLETED', 'ON_SITE', NOW(), '2026-01-01 09:00:00', NOW());

-- 302: agent 30's closed rental mandate, so another agent of the same tenant has a recorded Earned commission.
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, final_price
) VALUES
    (302, 1, 10, 30, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', 200000);

INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, score, created_at, modified_at, expires_at) VALUES
    (32, 1, 302, 30, 'ACCEPTED', 0.8, NOW(), NOW(), '2099-01-01 00:00:00');

-- Recorded Earned commissions (#941): 101/201 closed within 12 months, 108/207 closed 13 months ago, 109 an UNKNOWN
-- listing type (ignored), 302 agent 30's (never agent 20's), 991 Tenant 2's (never Tenant 1's).
INSERT INTO T_EARNED_COMMISSION(
    tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term, currency_code,
    commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 101, 20, 'RENTAL', NOW(), 8.33, 2940000, 12, 'XAF', 245000, NULL, NULL, 245000),
    (1, 108, 20, 'RENTAL', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), 5.00, 3600000, 12, 'XAF', 180000, NULL, NULL, 180000),
    (1, 201, 20, 'SALE', NOW(), 5.00, 240000000, NULL, 'XAF', 12000000, NULL, NULL, 12000000),
    (1, 207, 20, 'SALE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 13 MONTH), 5.00, 230000000, NULL, 'XAF', 11500000, NULL, NULL, 11500000),
    (1, 109, 20, 'UNKNOWN', NOW(), 5.00, 1000000, NULL, 'XAF', 50000, NULL, NULL, 50000),
    (1, 302, 30, 'RENTAL', NOW(), 5.00, 150000, 12, 'XAF', 7500, NULL, NULL, 7500),
    (2, 991, 90, 'RENTAL', NOW(), 5.00, 150000, 12, 'XAF', 7500, NULL, NULL, 7500);

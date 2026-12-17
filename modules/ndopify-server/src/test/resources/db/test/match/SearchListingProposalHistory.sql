-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (1001, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos');

-- 100: search customer   101: owner   200: agent 20 (user 11, the caller)   300: agent 30 (user 12)   900: other tenant
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (101, 1, 'owner@gmail.com', 'Owen', 'Er'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@gmail.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (11, 1, 101),
    (90, 2, 900);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201),
    (90, 2, 900, 2370201);

-- Searches: 1: APPROVED (agent 20)   2: UNDER_OFFER (agent 20)   3: CLOSED (agent 20)   4: CANCELLED (agent 20)
-- 5: APPROVED (agent 30)   6: APPROVED (agent 20)   9: other tenant
-- Listing mandates: 1201..1203: agent 20's   1204, 1205: agent 30's   209: other tenant's
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code
) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (2, 1, 10, 20, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (3, 1, 10, 20, 'CLOSED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (4, 1, 10, 20, 'CANCELLED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (5, 1, 10, 30, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (6, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (9, 2, 90, 90, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1201, 1, 11, 20, 'CANCELLED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1202, 1, 11, 20, 'CLOSED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1203, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1204, 1, 11, 30, 'CANCELLED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1205, 1, 11, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (209, 2, 90, 90, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF');

INSERT INTO T_MANDATE_NEIGHBORHOOD(mandate_id, neighborhood_id) VALUES
    (1, 1001);

-- 201: cancelled (agent 20)   202: rented (agent 20)   203: published (agent 20)
-- 204: cancelled (agent 30)   205: published (agent 30)   901: other tenant
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, rooms, price, currency_code, price_periodicity_type, title
) VALUES
    (201, 1, 1201, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled listing 201'),
    (202, 1, 1202, 20, 'RESIDENTIAL', 'RENTAL', 'RENTED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Rented listing 202'),
    (203, 1, 1203, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Published listing 203'),
    (204, 1, 1204, 30, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other agent cancelled listing 204'),
    (205, 1, 1205, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other agent published listing 205'),
    (901, 2, 209, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Other tenant listing 901');

-- Listing 201's proposal history: one match per sent status, across search-mandate statuses and agents.
-- 307 is ACCEPTED on an APPROVED search and a CANCELLED listing with no offer: hidden on a mandate-id-only read,
-- returned on a listing-id read.
INSERT INTO T_MATCH(
    id, tenant_id, mandate_id, listing_id, agent_id, status, score, ranking_score, listing_price, co_brokerage,
    created_at, modified_at, proposed_at, answered_at
) VALUES
    (301, 1, 1, 201, 20, 'PROPOSED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', NULL),
    (302, 1, 2, 201, 20, 'ACCEPTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (303, 1, 3, 201, 20, 'REJECTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (304, 1, 4, 201, 20, 'EXPIRED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-06 10:00:00'),
    (305, 1, 5, 201, 30, 'ACCEPTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (307, 1, 6, 201, 20, 'ACCEPTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (311, 1, 1, 202, 20, 'ACCEPTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (321, 1, 1, 203, 20, 'ACTIVE', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', NULL, NULL),
    (322, 1, 3, 203, 20, 'REJECTED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00'),
    (331, 1, 5, 205, 30, 'PROPOSED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', NULL),
    (332, 1, 5, 204, 30, 'PROPOSED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', NULL),
    (391, 2, 9, 901, 90, 'PROPOSED', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-02 10:00:00', NULL);

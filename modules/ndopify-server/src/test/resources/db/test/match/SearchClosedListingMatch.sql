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

-- Searches: 1: agent 20's APPROVED search   2: agent 30's search   9: other tenant's search
-- Listing mandates: 1201..1215, one per listing (T_LISTING.mandate_id is unique)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code
) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (2, 1, 10, 30, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (9, 2, 90, 90, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1201, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1202, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1203, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1204, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1205, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1206, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1208, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1209, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1210, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1211, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1212, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1213, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1214, 1, 11, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
    (1215, 1, 11, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF');

INSERT INTO T_MANDATE_NEIGHBORHOOD(mandate_id, neighborhood_id) VALUES
    (1, 1001);

-- 201: cancelled   202: rented   203: sold   204: cancelled   205: rented   206: cancelled
-- 208..212: cancelled   213: published   214: agent 30's cancelled   215: published
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, rooms, price, currency_code, price_periodicity_type, title
) VALUES
    (201, 1, 1201, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 201'),
    (202, 1, 1202, 20, 'RESIDENTIAL', 'RENTAL', 'RENTED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Rented apartment 202'),
    (203, 1, 1203, 20, 'RESIDENTIAL', 'RENTAL', 'SOLD', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Sold apartment 203'),
    (204, 1, 1204, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 204'),
    (205, 1, 1205, 20, 'RESIDENTIAL', 'RENTAL', 'RENTED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Rented apartment 205'),
    (206, 1, 1206, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 206'),
    (208, 1, 1208, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 208'),
    (209, 1, 1209, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 209'),
    (210, 1, 1210, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 210'),
    (211, 1, 1211, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 211'),
    (212, 1, 1212, 20, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Cancelled apartment 212'),
    (213, 1, 1213, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Published apartment 213'),
    (214, 1, 1214, 30, 'RESIDENTIAL', 'RENTAL', 'CANCELLED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Agent 30 cancelled apartment 214'),
    (215, 1, 1215, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 1001, 'APARTMENT', 2, 150000, 'XAF', 'MONTHLY', 'Published apartment 215');

-- Returned on mandate 1, status ACCEPTED: 101..106 (closed listings, ended offer within 3 days), 113 (published),
-- 114 (another agent's closed listing, co-brokerage).
-- Excluded: 108 (ended 4 days ago), 109 (no offer), 110 (newest offer still open), 111 (ACTIVE), 112 (PROPOSED).
-- 115 is a published ACTIVE match (the status filter's unchanged path).
INSERT INTO T_MATCH(
    id, tenant_id, mandate_id, listing_id, agent_id, status, score, ranking_score, listing_price, co_brokerage,
    created_at, modified_at
) VALUES
    (101, 1, 1, 201, 20, 'ACCEPTED', 0.91, 0.91, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (102, 1, 1, 202, 20, 'ACCEPTED', 0.92, 0.92, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (103, 1, 1, 203, 20, 'ACCEPTED', 0.93, 0.93, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (104, 1, 1, 204, 20, 'ACCEPTED', 0.94, 0.94, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (105, 1, 1, 205, 20, 'ACCEPTED', 0.95, 0.95, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (106, 1, 1, 206, 20, 'ACCEPTED', 0.96, 0.96, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (108, 1, 1, 208, 20, 'ACCEPTED', 0.88, 0.88, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (109, 1, 1, 209, 20, 'ACCEPTED', 0.87, 0.87, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (110, 1, 1, 210, 20, 'ACCEPTED', 0.86, 0.86, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (111, 1, 1, 211, 20, 'ACTIVE', 0.85, 0.85, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (112, 1, 1, 212, 20, 'PROPOSED', 0.84, 0.84, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (113, 1, 1, 213, 20, 'ACCEPTED', 0.90, 0.90, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (114, 1, 1, 214, 20, 'ACCEPTED', 0.99, 0.99, 150000, TRUE, '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (115, 1, 1, 215, 20, 'ACTIVE', 0.80, 0.80, 150000, FALSE, '2026-10-01 10:00:00', '2026-10-01 10:00:00');

-- Ended offers: 1001 owner-stage expiry (1 day), 1002 buyer refusal (2 days), 1003 owner refusal (1 day),
-- 1004 withdrawal (2 days), 1005 competing closure (2 days), 1006 buyer-stage expiry (1 day).
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    version, created_at, modified_at, deadline, owner_deadline, withdrawn_at, closed_at
) VALUES
    (1001, 1, 1, 101, 201, 'OFF-2026-000701', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 5 DAY, UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL),
    (1002, 1, 1, 102, 202, 'OFF-2026-000702', 'BUYER_REFUSED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() - INTERVAL 5 DAY, NULL, NULL, NULL),
    (1003, 1, 1, 103, 203, 'OFF-2026-000703', 'OWNER_REFUSED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 1 DAY,
     UTC_TIMESTAMP() - INTERVAL 5 DAY, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 1 DAY),
    (1004, 1, 1, 104, 204, 'OFF-2026-000704', 'WITHDRAWN', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() - INTERVAL 5 DAY, NULL, UTC_TIMESTAMP() - INTERVAL 2 DAY, NULL),
    (1005, 1, 1, 105, 205, 'OFF-2026-000705', 'CLOSED_BY_ACCEPTANCE', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() - INTERVAL 5 DAY, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 2 DAY),
    (1006, 1, 1, 106, 206, 'OFF-2026-000706', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL, NULL),
    (1008, 1, 1, 108, 208, 'OFF-2026-000708', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 4 DAY, NULL, NULL, NULL),
    -- 110: the older expired offer beside the newer open one
    (1011, 1, 1, 110, 210, 'OFF-2026-000711', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL, NULL),
    (1010, 1, 1, 110, 210, 'OFF-2026-000710', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 2 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL),
    -- 111: an ACTIVE match on a closed listing whose offer is recent (only ACCEPTED earns the stay)
    (1012, 1, 1, 111, 211, 'OFF-2026-000712', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL, NULL),
    -- 114: another agent's cancelled listing, co-brokerage
    (1014, 1, 1, 114, 214, 'OFF-2026-000714', 'EXPIRED', 150000, 'XAF', 'MONTHLY', 0,
     UTC_TIMESTAMP() - INTERVAL 10 DAY, UTC_TIMESTAMP() - INTERVAL 10 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL, NULL);

-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF'),
    (2, 'Autre', 'other.localhost', 'fr-CM', 'CM', 'EUR');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 100: customer   200: agent 20 (user 11, the caller)   300: agent 30 (user 12)
-- 500: tenant 2's agent (user 21)   501: tenant 2's customer
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'customer@example.com', 'Synthetic', 'Customer'),
    (200, 1, 'kim.possible@example.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@example.com', 'John', 'Doe'),
    (500, 2, 'tenant2.agent@example.com', 'Two', 'Agent'),
    (501, 2, 'tenant2.customer@example.com', 'Two', 'Customer');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@example.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@example.com', false, '2024-06-10 00:00:00'),
    (21, 'tenant2.agent@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false),
    (21, 2, 21, 500, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (50, 2, 501);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201),
    (90, 2, 500, 2370201);

-- 1: the caller's APPROVED SEARCH rental (the one offers are made on)
-- 2: the caller's ASSIGNED SEARCH rental (not approved)
-- 3: the caller's APPROVED LISTING rental (not a search)
-- 4: agent 30's APPROVED SEARCH rental
-- 5: the caller's APPROVED SEARCH sale (the sale draft)
-- 9: tenant 2's APPROVED SEARCH rental
-- 10..17, 19, 99: the listing mandates of the test listings below
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, created_at, modified_at
) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (2, 1, 10, 20, 'ASSIGNED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (4, 1, 10, 30, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5, 1, 10, 20, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 50000000, 'NONE', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (9, 2, 50, 90, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'EUR', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (10, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (11, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (12, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (13, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (14, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (15, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (16, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (17, 1, 10, 20, 'APPROVED', 'LISTING', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 50000000, 'NONE', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (19, 1, 10, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (97, 2, 50, 90, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'EUR', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (98, 2, 50, 90, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'EUR', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (99, 2, 50, 90, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'EUR', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 101: published rental (the main create)   102: another accepted match   103: sold   104: published sale
-- 105: active match   106: another mandate's match   107/108: already have an offer   109: agent 30's   901: tenant 2
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, property_type,
    price, currency_code, price_periodicity_type, advance_rent, security_deposit, lease_term, title,
    created_at, modified_at
) VALUES
    (101, 1, 10, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 200000, 'XAF', 'MONTHLY', 2, 3, 12, 'Synthetic apartment 101', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (102, 1, 11, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 102', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (103, 1, 12, 20, 'RESIDENTIAL', 'RENTAL', 'SOLD', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 103', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (104, 1, 17, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2370201, 'APARTMENT', 50000000, 'XAF', 'NONE', NULL, NULL, NULL, 'Synthetic apartment 104', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (105, 1, 13, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 105', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (106, 1, 14, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 106', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (107, 1, 15, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 107', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (108, 1, 16, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 108', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (109, 1, 19, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 109', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (901, 2, 99, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'EUR', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 901', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (902, 2, 97, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'EUR', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 902', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 1: accepted (the main create)   2: another accepted match   3: active   4: another mandate's match
-- 5: accepted on a sold listing   6: accepted on a sale listing (a rental mandate)   7: already has an offer
-- 8: the sale draft   9: tenant 2   10: another offer   11: agent 30's offer
INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status, created_at, modified_at) VALUES
    (1, 1, 1, 101, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (2, 1, 1, 102, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3, 1, 1, 105, 20, 'ACTIVE', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (4, 1, 2, 106, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5, 1, 1, 103, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (6, 1, 1, 104, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (7, 1, 1, 107, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (8, 1, 5, 104, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (9, 2, 9, 901, 90, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (10, 1, 1, 108, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (11, 1, 4, 109, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (12, 2, 98, 902, 90, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- Mandate 1's documents: 1001 a pay slip, 1002 a land title (both EXTRACTED),
-- 1003 an identity card (EXTRACTED, never eligible), 1004 a pay slip not extracted yet
-- 1005 a pay slip of another mandate
INSERT INTO T_MANDATE_DOCUMENT(
    id, tenant_id, mandate_id, type, title, status, data, data_version, issued_at, version, created_at, modified_at
) VALUES
    (1001, 1, 1, 'PAY_SLIP', 'Bulletin de paie synthetique', 'EXTRACTED',
     '{"detectedType":"PAY_SLIP","employerName":"Synthetic Corp","employeeName":"Synthetic Person","payMonth":"2026-08","grossSalary":500000,"netSalary":400000,"currency":"XAF","valid":true,"confidence":0.9}',
     1, '2026-08-01', 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (1002, 1, 1, 'LAND_TITLE', 'Titre foncier synthetique', 'EXTRACTED',
     '{"detectedType":"LAND_TITLE","titleNumber":"TF-SYNTH-001","owners":["Synthetic Owner"],"valid":true,"confidence":0.9}',
     1, '2026-02-01', 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (1003, 1, 1, 'NATIONAL_ID', 'Piece identite synthetique', 'EXTRACTED',
     '{"detectedType":"NATIONAL_ID","number":"SYNTH-001","firstName":"Synthetic","lastName":"Person","valid":true,"confidence":0.9}',
     1, '2026-01-01', 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (1004, 1, 1, 'PAY_SLIP', 'Bulletin non extrait', 'UPLOADED', NULL, NULL, NULL, 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (1005, 1, 2, 'PAY_SLIP', 'Bulletin autre mandat', 'EXTRACTED',
     '{"detectedType":"PAY_SLIP","employerName":"Other Corp","valid":true,"confidence":0.9}',
     1, '2026-08-01', 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 5001/5002: the caller's offers on mandate 1 (5002 is the newest)   5003: agent 30's   5004: tenant 2's
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, version, created_at, modified_at
) VALUES
    (5001, 1, 1, 7, 107, 'OFF-2026-000100', 'DRAFT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL, 'Offre synthetique', 0, '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (5002, 1, 1, 10, 108, 'OFF-2026-000101', 'DRAFT', 160000, 'XAF', 'MONTHLY', 1, 2, 6, NULL, 'Autre offre synthetique', 0, '2026-01-03 00:00:00', '2026-01-03 00:00:00'),
    (5003, 1, 4, 11, 109, 'OFF-2026-000102', 'DRAFT', 170000, 'XAF', 'MONTHLY', 1, 2, 6, NULL, 'Offre agent 30', 0, '2026-01-04 00:00:00', '2026-01-04 00:00:00'),
    (5004, 2, 9, 9, 901, 'OFF-2026-000099', 'DRAFT', 120000, 'EUR', 'MONTHLY', 1, 2, 6, NULL, 'Offre tenant 2', 0, '2026-01-05 00:00:00', '2026-01-05 00:00:00');

INSERT INTO T_OFFER_DOCUMENT(offer_id, document_id) VALUES
    (5001, 1001),
    (5001, 1002);

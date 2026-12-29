-- #934: the shared lease-agreement endpoint fixtures. Tenants 1 and 2, the listing Agent (agent 20, user 11), another
-- agent (30, user 12), the Owner (party 100, user 13), the Renter (party 101, user 14), an unrelated party (102,
-- user 15); rental listing mandates under offer with their listings, accepted offers and lease agreements in each
-- state. Every value is synthetic.
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, partner_central_url, e_signature_portal_url) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'https://partner.ndopify.com', 'https://sign.ndopify.com'),
    (2, 'Autre', 'other.localhost', 'fr-CM', 'CM', 'EUR', NULL, NULL);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'owner@example.com', 'Synthetic', 'Owner'),
    (101, 1, 'renter@example.com', 'Synthetic', 'Renter'),
    (102, 1, 'unrelated@example.com', 'Unrelated', 'Person'),
    (200, 1, 'kim.possible@example.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@example.com', 'John', 'Doe'),
    (500, 2, 'tenant2.agent@example.com', 'Two', 'Agent'),
    (501, 2, 'tenant2.owner@example.com', 'Two', 'Owner');

-- 11: agent 20 (the caller)   12: agent 30   13: the Owner customer   14: the Renter customer   15: unrelated
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@example.com', false, '2024-06-10 00:00:00'),
    (12, 'john.doe@example.com', false, '2024-06-10 00:00:00'),
    (13, 'owner@example.com', false, '2024-06-10 00:00:00'),
    (14, 'renter@example.com', false, '2024-06-10 00:00:00'),
    (15, 'unrelated@example.com', false, '2024-06-10 00:00:00'),
    (21, 'tenant2.agent@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 300, false),
    (13, 1, 13, 100, false),
    (14, 1, 14, 101, false),
    (15, 1, 15, 102, false),
    (21, 2, 21, 500, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (10, 1, 100, '+237699000001'),
    (11, 1, 101, '+237699000002'),
    (50, 2, 501, '+237699000050');

INSERT INTO T_AGENT(id, tenant_id, party_id, whatsapp_number, city_id) VALUES
    (20, 1, 200, '+237699000020', 2370201),
    (30, 1, 300, '+237699000030', 2370201),
    (90, 2, 500, '+237699000090', 2370201);

-- 3014: the main rental listing mandate UNDER_OFFER with an accepted rental Offer and a draft Lease agreement
-- 3015: the Renter's search mandate of 3014's accepted Offer (agent 30)
-- 3016: rental listing APPROVED   3017: sale listing UNDER_OFFER   3018: search mandate APPROVED
-- 3019: rental listing UNDER_OFFER whose accepted Offer has no lease term
-- 3020: rental listing UNDER_OFFER with no accepted Offer
-- 3021: rental listing CLOSED   3022: rental listing UNDER_OFFER whose accepted Offer has closedAt
-- 3041/3026: UNDER_OFFER with a cancelled / expired Lease agreement on the accepted Offer
-- 3027/3028: UNDER_OFFER with a PENDING_SIGNATURE / SIGNED Lease agreement on the accepted Offer
-- 3029: UNDER_OFFER with an accepted Offer and no Lease agreement (the create target)
-- 3030: UNDER_OFFER with a PENDING_SIGNATURE Lease agreement whose Owner signed
-- 3037-3042: UNDER_OFFER with an incomplete DRAFT Lease agreement (one required field missing each)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, lease_term, security_deposit, advance_rent,
    approved_at, created_at, modified_at
) VALUES
    (3014, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '3', 295000, 'MONTHLY', 'XAF', 12, 3, 2, '2026-01-01 00:00:00', '2025-12-20 00:00:00', '2026-01-10 00:00:00'),
    (3015, 1, 11, 30, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 295000, 'MONTHLY', 'XAF', 12, 3, 2, '2026-01-01 00:00:00', '2025-12-20 00:00:00', '2026-01-10 00:00:00'),
    (3016, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3017, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'SALE', 'RESIDENTIAL', 2370201, 'APARTMENT', '3', 50000000, 'NONE', 'XAF', NULL, NULL, NULL, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3018, 1, 11, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3019, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3020, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3021, 1, 10, 20, 'CLOSED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3022, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3041, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3026, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3027, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3028, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3029, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 300000, 'MONTHLY', 'XAF', 12, 3, 2, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3030, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3037, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3038, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3039, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3040, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3042, 1, 10, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 210000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3031, 1, 10, 20, 'CANCELLED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, NULL, '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3033, 1, 11, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 200000, 'MONTHLY', 'XAF', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3098, 2, 50, 90, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 120000, 'MONTHLY', 'EUR', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3099, 2, 50, 90, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 120000, 'MONTHLY', 'EUR', 12, 2, 1, '2026-01-01 00:00:00', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, property_type,
    price, currency_code, price_periodicity_type, advance_rent, security_deposit, lease_term, title,
    created_at, modified_at
) VALUES
    (5114, 1, 3014, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 295000, 'XAF', 'MONTHLY', 2, 3, 12, 'Synthetic apartment 5114', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5119, 1, 3019, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 200000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5119', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5120, 1, 3020, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 200000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5120', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5122, 1, 3022, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 200000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5122', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5125, 1, 3041, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5125', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5126, 1, 3026, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5126', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5127, 1, 3027, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5127', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5128, 1, 3028, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5128', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5129, 1, 3029, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 300000, 'XAF', 'MONTHLY', 2, 3, 12, 'Synthetic apartment 5129', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5130, 1, 3030, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5130', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5137, 1, 3037, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5137', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5138, 1, 3038, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5138', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5139, 1, 3039, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5139', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5140, 1, 3040, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5140', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5142, 1, 3042, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 210000, 'XAF', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5142', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5199, 2, 3099, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 120000, 'EUR', 'MONTHLY', 1, 2, 12, 'Synthetic apartment 5199', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status, created_at, modified_at) VALUES
    (1, 1, 3015, 5114, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (2, 1, 3015, 5119, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (3, 1, 3015, 5122, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (4, 1, 3015, 5125, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (5, 1, 3015, 5126, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (6, 1, 3015, 5127, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (7, 1, 3015, 5128, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (8, 2, 3098, 5199, 90, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (9, 1, 3015, 5129, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (10, 1, 3015, 5130, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (11, 1, 3015, 5137, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (12, 1, 3015, 5138, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (13, 1, 3015, 5139, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (14, 1, 3015, 5140, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (15, 1, 3015, 5142, 30, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, version, created_at, modified_at
) VALUES
    (9004, 1, 3015, 1, 5114, 'OFF-2026-000004', 'OWNER_APPROVED', 295000, 'XAF', 'MONTHLY', 2, 3, 12, NULL, 'Offre synthetique', 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9005, 1, 3015, 2, 5119, 'OFF-2026-000005', 'OWNER_APPROVED', 200000, 'XAF', 'MONTHLY', 1, 2, NULL, NULL, 'Offre synthetique', 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9006, 1, 3015, 3, 5122, 'OFF-2026-000006', 'OWNER_APPROVED', 200000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9007, 1, 3015, 4, 5125, 'OFF-2026-000007', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9008, 1, 3015, 5, 5126, 'OFF-2026-000008', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9009, 1, 3015, 6, 5127, 'OFF-2026-000009', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9010, 1, 3015, 7, 5128, 'OFF-2026-000010', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9011, 1, 3015, 9, 5129, 'OFF-2026-000011', 'OWNER_APPROVED', 300000, 'XAF', 'MONTHLY', 2, 3, 12, NULL, 'Offre synthetique', 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9012, 1, 3015, 9, 5129, 'OFF-2026-000012', 'OWNER_REFUSED', 290000, 'XAF', 'MONTHLY', 2, 3, 12, NULL, NULL, 0, '2026-01-04 00:00:00', '2026-01-09 00:00:00'),
    (9013, 1, 3015, 10, 5130, 'OFF-2026-000013', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9020, 1, 3015, 11, 5137, 'OFF-2026-000020', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9021, 1, 3015, 12, 5138, 'OFF-2026-000021', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9022, 1, 3015, 13, 5139, 'OFF-2026-000022', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9023, 1, 3015, 14, 5140, 'OFF-2026-000023', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9024, 1, 3015, 15, 5142, 'OFF-2026-000024', 'OWNER_APPROVED', 210000, 'XAF', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00'),
    (9099, 2, 3098, 8, 5199, 'OFF-2026-000099', 'OWNER_APPROVED', 120000, 'EUR', 'MONTHLY', 1, 2, 12, NULL, NULL, 0, '2026-01-05 00:00:00', '2026-01-10 00:00:00');

-- 9006's Deal ended (closedAt set): the accepted Offer is no longer current
UPDATE T_OFFER SET closed_at = '2026-01-15 00:00:00' WHERE id = 9006;

INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, auto_renewal, commission_rate,
    commission_rate_percent, signature_requested_at, signature_deadline, created_at, version
) VALUES
    ('ctr-3014', 1, 'MNDT-2020-000014', 'LISTING', 'SIGNED', NULL, NULL, 12, false, 5, 5.00, NULL, NULL, '2026-01-01 00:00:00', 0),
    ('ctr-lease-3014', 1, 'BAIL-2020-000001', 'LEASE_AGREEMENT', 'DRAFT', 'https://storage.example.com/lease/ctr-lease-3014.pdf', NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3041', 1, 'BAIL-2020-000002', 'LEASE_AGREEMENT', 'CANCELLED', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3026', 1, 'BAIL-2020-000003', 'LEASE_AGREEMENT', 'EXPIRED', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3027', 1, 'BAIL-2020-000004', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE', 'https://storage.example.com/lease/ctr-lease-3027-old.html', 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa', 12, false, NULL, NULL, '2026-01-11 00:00:00', '2026-01-18 00:00:00', '2026-01-10 00:00:00', 0),
    ('ctr-lease-3028', 1, 'BAIL-2020-000005', 'LEASE_AGREEMENT', 'SIGNED', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-empty', 1, 'BAIL-2020-000006', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3033', 1, 'BAIL-2020-000007', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3034', 1, 'BAIL-2020-000008', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3035', 1, 'BAIL-2020-000009', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3036', 1, 'BAIL-2020-000010', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3019', 1, 'BAIL-2020-000011', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3030', 1, 'BAIL-2020-000012', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE', 'https://storage.example.com/lease/ctr-lease-3030-old.html', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb', 12, false, NULL, NULL, '2026-01-11 00:00:00', '2026-01-18 00:00:00', '2026-01-10 00:00:00', 0),
    ('ctr-lease-3037', 1, 'BAIL-2020-000013', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3038', 1, 'BAIL-2020-000014', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3039', 1, 'BAIL-2020-000015', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3040', 1, 'BAIL-2020-000016', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-3042', 1, 'BAIL-2020-000017', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0),
    ('ctr-lease-9', 2, 'BAIL-2020-000009', 'LEASE_AGREEMENT', 'DRAFT', NULL, NULL, 12, false, NULL, NULL, NULL, NULL, '2026-01-10 00:00:00', 0);

INSERT INTO T_CONTRACT_PARTY(
    id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed, ip_address, user_agent, signed_at
) VALUES
    ('cp-owner-3014', 1, 'ctr-lease-3014', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, false, NULL, NULL, NULL),
    ('cp-renter-3014', 1, 'ctr-lease-3014', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL),
    ('cp-agent-3014', 1, 'ctr-lease-3014', 200, 'AGENT', 'Kim Possible', 'kim.possible@example.com', false, false, '10.0.0.1', 'Mozilla/5.0', NULL),
    ('cp-mandator-3014', 1, 'ctr-3014', 100, 'MANDATOR', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.2', 'Mozilla/5.0', '2026-01-02 00:00:00'),
    ('cp-owner-3027', 1, 'ctr-lease-3027', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, false, NULL, NULL, NULL),
    ('cp-renter-3027', 1, 'ctr-lease-3027', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL),
    ('cp-agent-3027', 1, 'ctr-lease-3027', 200, 'AGENT', 'Kim Possible', 'kim.possible@example.com', false, false, '10.0.0.1', 'Mozilla/5.0', NULL),
    ('cp-owner-3030', 1, 'ctr-lease-3030', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.3', 'Mozilla/5.0', '2026-01-12 00:00:00'),
    ('cp-renter-3030', 1, 'ctr-lease-3030', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL),
    ('cp-agent-3030', 1, 'ctr-lease-3030', 200, 'AGENT', 'Kim Possible', 'kim.possible@example.com', false, false, '10.0.0.1', 'Mozilla/5.0', NULL),
    ('cp-9', 2, 'ctr-lease-9', 501, 'OWNER', 'Two Owner', 'tenant2.owner@example.com', true, false, NULL, NULL, NULL);

INSERT INTO T_LEASE_AGREEMENT(
    contract_id, tenant_id, mandate_id, offer_id, lease_start_date, owner_id_type, owner_id_number, renter_id_type,
    renter_id_number, permitted_use, restrictions, taxes_bearer, upkeep_bearer, structure_bearer, alterations_bearer,
    utilities_bearer, special_conditions
) VALUES
    ('ctr-lease-3014', 1, 3014, 9004, '2026-02-01', 'NATIONAL_ID', 'FICTIF-000001', 'PASSPORT', 'FICTIF-000002',
     'Habitation principale', 'Aucun commerce ni activite professionnelle dans le bien.', 'RENTER', 'RENTER', 'OWNER',
     'RENTER', 'RENTER', 'Conditions particulieres synthetiques.'),
    ('ctr-lease-3041', 1, 3041, 9007, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3026', 1, 3026, 9008, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3027', 1, 3027, 9009, '2026-03-01', 'NATIONAL_ID', 'FICTIF-000011', 'PASSPORT', 'FICTIF-000012',
     'Habitation principale', 'Aucun commerce ni activite professionnelle dans le bien.', 'RENTER', 'RENTER', 'OWNER',
     'RENTER', 'RENTER', 'Conditions particulieres synthetiques.'),
    ('ctr-lease-3028', 1, 3028, 9010, '2026-03-01', NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3030', 1, 3030, 9013, '2026-03-01', 'NATIONAL_ID', 'FICTIF-000021', 'PASSPORT', 'FICTIF-000022',
     'Habitation principale', 'Aucun commerce ni activite professionnelle dans le bien.', 'RENTER', 'RENTER', 'OWNER',
     'RENTER', 'RENTER', 'Conditions particulieres synthetiques.'),
    ('ctr-lease-3019', 1, 3019, 9005, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3037', 1, 3037, 9020, NULL, 'NATIONAL_ID', 'FICTIF-000031', 'PASSPORT', 'FICTIF-000032',
     'Habitation principale', NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3038', 1, 3038, 9021, '2026-03-01', NULL, 'FICTIF-000041', 'PASSPORT', 'FICTIF-000042',
     'Habitation principale', NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3039', 1, 3039, 9022, '2026-03-01', 'NATIONAL_ID', NULL, 'PASSPORT', 'FICTIF-000052',
     'Habitation principale', NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3040', 1, 3040, 9023, '2026-03-01', 'NATIONAL_ID', 'FICTIF-000061', NULL, 'FICTIF-000062',
     'Habitation principale', NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3042', 1, 3042, 9024, '2026-03-01', 'NATIONAL_ID', 'FICTIF-000071', 'PASSPORT', NULL,
     'Habitation principale', NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3033', 1, 3033, 9005, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3034', 1, 3017, 9005, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3035', 1, 3016, 9005, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-3036', 1, 3014, 9012, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL),
    ('ctr-lease-9', 2, 3099, 9099, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'RENTER', 'RENTER', 'OWNER', 'RENTER', 'RENTER', NULL);

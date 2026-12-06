-- On top of OfferEndpoint.sql: a listing (130) owned by agent 30, distinct from the search agent (20), its received
-- thread (7001/7002 and the non-received 7003/7004), an empty listing (131), and another agent (40).
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (101, 1, 'other.customer@example.com', 'Other', 'Customer'),
    (102, 1, 'owner@example.com', 'Synthetic', 'Owner'),
    (103, 1, 'other.agent@example.com', 'Other', 'Agent');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (13, 'other.agent@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (13, 1, 13, 103, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (11, 1, 101),
    (12, 1, 102);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (40, 1, 103, 2370201);

-- 6 / 7: agent 20's APPROVED SEARCH mandates, of customers 10 and 11
-- 30 / 31: agent 30's APPROVED LISTING mandates, of the owner customer 12
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, created_at, modified_at
) VALUES
    (6, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (7, 1, 11, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (30, 1, 12, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (31, 1, 12, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 130: B's property, receiving the offers   131: B's property without an offer
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, property_type,
    price, currency_code, price_periodicity_type, advance_rent, security_deposit, lease_term, title,
    created_at, modified_at
) VALUES
    (130, 1, 30, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12,
     'Synthetic apartment 130', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (131, 1, 31, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12,
     'Synthetic apartment 131', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status, created_at, modified_at) VALUES
    (30, 1, 6, 130, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (31, 1, 7, 130, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 7001: BUYER_SIGNED   7002: WITH_AGENT (the snapshot proves the frozen documents)   7003/7004: not received
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, forwarded_at, link_id, sent_at, deadline,
    content_hash, snapshot, version, created_at, modified_at
) VALUES
    (7001, 1, 6, 30, 130, 'OFF-2026-000300', 'BUYER_SIGNED', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, '00000000-0000-4000-8000-000000007001', '2026-01-10 10:00:00', '2099-01-17 10:00:00',
     'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa', NULL, 0, '2026-01-02 00:00:00',
     '2026-01-02 00:00:00'),
    (7002, 1, 7, 31, 130, 'OFF-2026-000301', 'WITH_AGENT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '00000000-0000-4000-8000-000000007002', '2026-01-10 10:00:00',
     '2099-01-17 10:00:00', 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
     '{"documents":[{"type":"PAY_SLIP","title":"Bulletin fige","fields":[{"key":"grossSalary","value":"420000"}],"issuedAt":"2026-07-01"}]}',
     0, '2026-01-03 00:00:00', '2026-01-03 00:00:00'),
    (7003, 1, 6, 30, 130, 'OFF-2026-000302', 'DRAFT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, NULL, NULL, NULL, NULL, NULL, 0, '2026-01-04 00:00:00', '2026-01-04 00:00:00'),
    (7004, 1, 6, 30, 130, 'OFF-2026-000303', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, '00000000-0000-4000-8000-000000007004', '2026-01-10 10:00:00', '2099-01-17 10:00:00',
     'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa', NULL, 0, '2026-01-05 00:00:00',
     '2026-01-05 00:00:00');

-- A document of search mandate 6, announced by its DRAFT (7003): A reads its id, B and an admin do not
INSERT INTO T_MANDATE_DOCUMENT(
    id, tenant_id, mandate_id, type, title, status, data, data_version, issued_at, version, created_at, modified_at
) VALUES
    (1010, 1, 6, 'PAY_SLIP', 'Bulletin mandat 6', 'EXTRACTED',
     '{"detectedType":"PAY_SLIP","employerName":"Synthetic Corp","valid":true,"confidence":0.9}',
     1, '2026-08-01', 0, '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_OFFER_DOCUMENT(offer_id, document_id) VALUES
    (7003, 1010);

-- 7001 and 7002 signed by their buyers; 7002's owner refused on the phone, relayed by B (agent 30)
INSERT INTO T_OFFER_SIGNATURE(
    id, tenant_id, offer_id, role, decision, party_id, legal_name, legal_email, decided_at, reason, relayed,
    relayed_by_agent_id, relayed_by_name
) VALUES
    (10, 1, 7001, 'BUYER', 'SIGNED', 100, 'Synthetic Customer', 'customer@example.com', '2026-02-01 09:30:00',
     NULL, false, NULL, NULL),
    (11, 1, 7002, 'BUYER', 'SIGNED', 101, 'Other Customer', 'other.customer@example.com', '2026-02-02 09:30:00',
     NULL, false, NULL, NULL),
    (12, 1, 7002, 'OWNER', 'REFUSED', 102, 'Synthetic Owner', 'owner@example.com', '2026-02-03 09:30:00',
     'PRICE', true, 30, 'John Doe');

-- 7005: EXPIRED after reaching the owner (B received it)   7006: EXPIRED at the buyer stage (B never did)
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    forwarded_at, transmitted_at, owner_deadline, expired_at, version, created_at, modified_at
) VALUES
    (7005, 1, 7, 31, 130, 'OFF-2026-000304', 'EXPIRED', 150000, 'XAF', 'MONTHLY',
     '2026-01-12 10:00:00', '2026-01-13 10:00:00', '2026-01-20 10:00:00', '2026-01-21 10:00:00', 0,
     '2026-01-06 00:00:00', '2026-01-06 00:00:00'),
    (7006, 1, 6, 30, 130, 'OFF-2026-000305', 'EXPIRED', 150000, 'XAF', 'MONTHLY',
     NULL, NULL, NULL, '2026-01-18 10:00:00', 0,
     '2026-01-07 00:00:00', '2026-01-07 00:00:00');

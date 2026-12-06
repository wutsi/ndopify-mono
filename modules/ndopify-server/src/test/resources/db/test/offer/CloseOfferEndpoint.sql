-- On top of OfferEndpoint.sql and HandoffOfferEndpoint.sql: offers accepted by the owner (both mandates under offer),
-- their signatures, and the visits a close sweeps. The listing mandates 20 (listing 120) and 17 (listing 104) belong
-- to the deals; 21 (listing 121) is deliberately left APPROVED for the refuse test.

-- The mandates of the accepted offers are under offer, approved on a fixed date (each closed age counts from it)
UPDATE T_MANDATE SET status = 'UNDER_OFFER', approved_at = '2026-01-05 08:00:00'
WHERE id IN (1, 20, 5, 17, 4, 19, 12);

-- Tenant 2's accepted deal
UPDATE T_MANDATE SET status = 'UNDER_OFFER', approved_at = '2026-01-05 08:00:00' WHERE id IN (9, 99);

-- The owner of listings 120/121 (party 102) answers from the e-signature portal
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (15, 'owner@example.com', false, '2024-06-10 00:00:00');
INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (15, 1, 15, 102, false);

-- 6300: the accepted rental (search 1, listing 120)      6301: the accepted sale (search 5, listing 104)
-- 6302: accepted, its listing 103 not PUBLISHED            6303: accepted, listing mandate 21 back to APPROVED
-- 6304: still with the owner (not accepted)                6305: tenant 2's accepted offer
-- 6306: another search agent's accepted offer (search 4)   6307: the stale version (3)
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, forwarded_at, transmitted_at, closed_at,
    link_id, sent_at, deadline, version, created_at, modified_at
) VALUES
    (6300, 1, 1, 20, 120, 'OFF-2026-000300', 'OWNER_APPROVED', 245000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006300', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6301, 1, 5, 8, 104, 'OFF-2026-000301', 'OWNER_APPROVED', 240000000, 'XAF', 'NONE', NULL, NULL, NULL, 1000000,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006301', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6302, 1, 1, 5, 103, 'OFF-2026-000302', 'OWNER_APPROVED', 180000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006302', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6303, 1, 1, 21, 121, 'OFF-2026-000303', 'OWNER_APPROVED', 180000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006303', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6304, 1, 1, 20, 120, 'OFF-2026-000304', 'WITH_OWNER', 245000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006304', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6305, 2, 9, 9, 901, 'OFF-2026-000305', 'OWNER_APPROVED', 120000, 'EUR', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006305', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6306, 1, 4, 11, 109, 'OFF-2026-000306', 'OWNER_APPROVED', 170000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006306', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6307, 1, 1, 20, 120, 'OFF-2026-000307', 'OWNER_APPROVED', 245000, 'XAF', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006307', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 3,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

-- The buyer's and the owner's signatures of 6300 (the closed pages read both approval dates)
INSERT INTO T_OFFER_SIGNATURE(
    id, tenant_id, offer_id, role, decision, party_id, legal_name, legal_email, decided_at, ip_address, user_agent,
    signature_salt, signature_hash, qr_code_url, created_at
) VALUES
    (6300, 1, 6300, 'BUYER', 'SIGNED', 100, 'Synthetic Customer', 'customer@example.com', '2026-01-11 09:30:00',
     '192.168.1.10', 'Mozilla/5.0 (Synthetic)', '0123456789abcdef0123456789abcdef',
     'dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd',
     'https://storage.example.com/offer/qr-6300-buyer.png', '2026-01-11 09:30:00'),
    (6301, 1, 6300, 'OWNER', 'SIGNED', 102, 'Synthetic Owner', 'owner@example.com', '2026-01-15 14:00:00',
     '192.168.1.11', 'Mozilla/5.0 (Synthetic)', 'fedcba9876543210fedcba9876543210',
     'eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee',
     'https://storage.example.com/offer/qr-6300-owner.png', '2026-01-15 14:00:00');

-- The visits of the deal: two open on the search side, one open on the listing side, a CHECKED_IN one (left alone),
-- an already cancelled one and a completed one.
INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type, created_by, requested_at,
    scheduled_at, created_at
) VALUES
    (7001, 1, 1, 1, 101, 20, 10, 'CONFIRMED', 'ON_SITE', 'CUSTOMER', '2026-01-06 10:00:00', '2026-01-08 10:00:00', '2026-01-06 10:00:00'),
    (7002, 1, 20, 1, 120, 20, 10, 'REQUESTED', 'ON_SITE', 'CUSTOMER', '2026-01-06 10:00:00', NULL, '2026-01-06 10:00:00'),
    (7003, 1, 20, 20, 120, 30, 12, 'CONFIRMED', 'ON_SITE', 'AGENT', '2026-01-06 10:00:00', '2026-01-08 10:00:00', '2026-01-06 10:00:00'),
    (7004, 1, 20, 1, 120, 20, 10, 'CHECKED_IN', 'ON_SITE', 'CUSTOMER', '2026-01-06 10:00:00', '2026-01-08 10:00:00', '2026-01-06 10:00:00'),
    (7005, 1, 20, 1, 120, 20, 10, 'CANCELLED', 'ON_SITE', 'CUSTOMER', '2026-01-06 10:00:00', NULL, '2026-01-06 10:00:00'),
    (7006, 1, 20, 1, 120, 20, 10, 'COMPLETED', 'ON_SITE', 'CUSTOMER', '2026-01-06 10:00:00', '2026-01-07 10:00:00', '2026-01-06 10:00:00');

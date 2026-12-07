-- On top of OfferEndpoint.sql: a listing agent (30) and its owner (customer 12), distinct from the search agent (20) and
-- the buyer (customer 10), the portals the notifications link to, and the offers of each handoff stage.
UPDATE T_TENANT SET partner_central_url = 'https://partner.ndopify.com',
                    e_signature_portal_url = 'https://sign.ndopify.com',
                    date_format = 'dd/MM/yyyy'
WHERE id = 1;
UPDATE T_AGENT SET whatsapp_number = '+237699000001' WHERE id = 20;
UPDATE T_AGENT SET whatsapp_number = '+237699000002' WHERE id = 30;

-- 102: the owner of listing 120 and 121, customer 12 (customer 11 is AnswerOfferEndpoint.sql's other customer)
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (102, 1, 'owner@example.com', 'Synthetic', 'Owner');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (12, 1, 102);

-- 20: agent 30's APPROVED LISTING mandate for listing 120
-- 21: agent 20's APPROVED LISTING mandate for listing 121, its own inventory, with the distinct owner (customer 12)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code, created_at, modified_at
) VALUES
    (20, 1, 12, 30, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (21, 1, 12, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 180000, 'MONTHLY',
     'XAF', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 120: the property B lists   121: agent 20's own listing, whose owner is still the distinct customer 12
INSERT INTO T_LISTING(
    id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, property_type,
    price, currency_code, price_periodicity_type, advance_rent, security_deposit, lease_term, title,
    created_at, modified_at
) VALUES
    (120, 1, 20, 30, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12,
     'Synthetic apartment 120', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (121, 1, 21, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 'APARTMENT', 180000, 'XAF', 'MONTHLY', 1, 2, 12,
     'Synthetic apartment 121', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status, created_at, modified_at) VALUES
    (20, 1, 1, 120, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00'),
    (21, 1, 1, 121, 20, 'ACCEPTED', '2026-01-01 00:00:00', '2026-01-01 00:00:00');

-- 6001: buyer-signed, forwarded to B   6002: buyer-signed on the search agent's own inventory (listing 121)
-- 6003: received by B (with-agent)   6005/6006: relayable by B   6007: already answered
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, forwarded_at, transmitted_at, closed_at,
    link_id, sent_at, deadline, version, created_at, modified_at
) VALUES
    (6001, 1, 1, 20, 120, 'OFF-2026-000200', 'BUYER_SIGNED', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, NULL, NULL, '00000000-0000-4000-8000-000000006001', '2026-01-10 10:00:00',
     '2099-01-17 10:00:00', 0, '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6002, 1, 1, 21, 121, 'OFF-2026-000201', 'BUYER_SIGNED', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, NULL, NULL, '00000000-0000-4000-8000-000000006002', '2026-01-10 10:00:00',
     '2099-01-17 10:00:00', 0, '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6003, 1, 1, 20, 120, 'OFF-2026-000202', 'WITH_AGENT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', NULL, NULL, '00000000-0000-4000-8000-000000006003',
     '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0, '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6005, 1, 1, 20, 120, 'OFF-2026-000203', 'WITH_AGENT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', NULL, NULL, '00000000-0000-4000-8000-000000006005',
     '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0, '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6006, 1, 1, 20, 120, 'OFF-2026-000204', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006006', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6007, 1, 1, 20, 120, 'OFF-2026-000205', 'OWNER_REFUSED', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', '2026-01-14 10:00:00',
     '00000000-0000-4000-8000-000000006007', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

-- 6008: expired after reaching the owner (B may still relay)   6009: expired at the buyer stage (never relayable)
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    forwarded_at, transmitted_at, owner_deadline, expired_at, version, created_at, modified_at
) VALUES
    (6008, 1, 1, 20, 120, 'OFF-2026-000220', 'EXPIRED', 150000, 'XAF', 'MONTHLY',
     '2026-01-12 10:00:00', '2026-01-13 10:00:00', '2026-01-20 10:00:00', '2026-01-21 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6009, 1, 1, 20, 120, 'OFF-2026-000221', 'EXPIRED', 150000, 'XAF', 'MONTHLY',
     NULL, NULL, NULL, '2026-01-18 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

-- On top of OfferEndpoint.sql: the offers sent to their buyer, the buyer's and another customer's sign-in, the
-- portal the QR codes point to, and Partner Central, where the agent's answer notification links to
UPDATE T_TENANT SET e_signature_portal_url = 'https://sign.ndopify.com', partner_central_url = 'https://partner.ndopify.com' WHERE id = 1;
UPDATE T_TENANT SET e_signature_portal_url = 'https://sign.other.localhost' WHERE id = 2;

-- 101: another customer of tenant 1
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (101, 1, 'other.customer@example.com', 'Other', 'Customer');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (11, 1, 101);

-- 13: the buyer (customer 10, party 100)   14: another customer (party 101)   22: tenant 2's buyer (party 501)
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (13, 'customer@example.com', false, '2024-06-10 00:00:00'),
    (14, 'other.customer@example.com', false, '2024-06-10 00:00:00'),
    (22, 'tenant2.customer@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (13, 1, 13, 100, false),
    (14, 1, 14, 101, false),
    (22, 2, 22, 501, false);

-- 5001: awaiting the buyer   5002: awaiting the buyer, past its deadline (the job has not run)
-- 5003: signed by the buyer (agent 30's mandate, same customer)   5004: tenant 2's, signed
UPDATE T_OFFER SET
    status = 'AWAITING_BUYER',
    link_id = '00000000-0000-4000-8000-000000005001',
    sent_at = '2026-01-10 10:00:00',
    deadline = '2099-01-17 10:00:00',
    content_hash = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
    snapshot = '{"documents":[{"type":"PAY_SLIP","title":"Bulletin de paie synthetique","fields":[{"key":"grossSalary","value":"500000"}]}]}'
WHERE id = 5001;

UPDATE T_OFFER SET
    status = 'AWAITING_BUYER',
    link_id = '00000000-0000-4000-8000-000000005002',
    sent_at = '2026-01-10 10:00:00',
    deadline = '2026-01-17 10:00:00',
    content_hash = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
    snapshot = '{"documents":[]}'
WHERE id = 5002;

UPDATE T_OFFER SET
    status = 'BUYER_SIGNED',
    link_id = '00000000-0000-4000-8000-000000005003',
    sent_at = '2026-01-10 10:00:00',
    deadline = '2099-01-17 10:00:00',
    content_hash = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
    snapshot = '{"documents":[]}'
WHERE id = 5003;

UPDATE T_OFFER SET
    status = 'BUYER_SIGNED',
    link_id = '00000000-0000-4000-8000-000000005004',
    sent_at = '2026-01-10 10:00:00',
    deadline = '2099-01-17 10:00:00',
    content_hash = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
    snapshot = '{"documents":[]}'
WHERE id = 5004;

INSERT INTO T_OFFER_SIGNATURE(
    id, tenant_id, offer_id, role, decision, party_id, legal_name, legal_email, decided_at, ip_address, user_agent,
    signature_salt, signature_hash, qr_code_url
) VALUES
    (1, 1, 5003, 'BUYER', 'SIGNED', 100, 'Synthetic Customer', 'customer@example.com', '2026-01-11 09:30:00',
     '192.168.1.10', 'Mozilla/5.0 (Synthetic)', '0123456789abcdef0123456789abcdef',
     'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb', 'https://storage.example.com/offer/qr-5003.png'),
    (2, 2, 5004, 'BUYER', 'SIGNED', 501, 'Two Customer', 'tenant2.customer@example.com', '2026-01-11 09:30:00',
     '192.168.1.11', 'Mozilla/5.0 (Synthetic)', '0123456789abcdef0123456789abcdef',
     'cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc', 'https://storage.example.com/offer/qr-5004.png');

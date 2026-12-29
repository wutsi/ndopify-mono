-- #935: the Lease agreement lifecycle fixtures. Tenant 1, users 11 (Owner party 100), 12 (Renter party 101) and
-- 13 (listing Agent party 200); the lease Contracts of the last signature, the expiry, the renewal, the reminder and
-- the stop cases. Every value is synthetic.
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code, partner_central_url, e_signature_portal_url, date_format, active) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'https://partner.ndopify.com', 'https://sign.ndopify.com', 'dd/MM/yyyy', true);

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'owner@example.com', 'Synthetic', 'Owner'),
    (101, 1, 'renter@example.com', 'Synthetic', 'Renter'),
    (200, 1, 'agent@example.com', 'Serge', 'Ngono');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'owner@example.com', false, '2024-06-10 00:00:00'),
    (12, 'renter@example.com', false, '2024-06-10 00:00:00'),
    (13, 'agent@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 100, false),
    (12, 1, 12, 101, false),
    (13, 1, 13, 200, false);

-- c-lease-1: awaiting signature, Owner already signed, its content stored by the test
-- c-lease-2: awaiting signature whose deadline passed   c-lease-3: awaiting signature, deadline in the future
-- c-lease-4: signed, auto-renewal off, end date past   c-lease-5: signed, auto-renewal on, end date past (renews)
-- c-lease-6: signed, auto-renewal on, end date in 20 days (reminded, stoppable)
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, content_url, content_hash, duration_months, auto_renewal, signature_requested_at, signature_deadline, valid_from, valid_until, created_at, signed_at) VALUES
    ('c-lease-1', 1, 'BAIL-2026-000001', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE', NULL, NULL, 12, false, '2026-01-01 00:00:00', '2099-06-01 00:00:00', NULL, NULL, '2026-01-01 00:00:00', NULL),
    ('c-lease-2', 1, 'BAIL-2026-000002', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE', 'https://s.example/c2.html', '1111111111111111111111111111111111111111111111111111111111111111', 12, false, '2019-05-25 00:00:00', '2020-06-01 00:00:00', NULL, NULL, '2019-05-20 00:00:00', NULL),
    ('c-lease-3', 1, 'BAIL-2026-000003', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE', 'https://s.example/c3.html', '2222222222222222222222222222222222222222222222222222222222222222', 12, false, '2026-01-01 00:00:00', '2099-06-01 00:00:00', NULL, NULL, '2026-01-01 00:00:00', NULL),
    ('c-lease-4', 1, 'BAIL-2026-000004', 'LEASE_AGREEMENT', 'SIGNED', 'https://s.example/c4.html', '3333333333333333333333333333333333333333333333333333333333333333', 12, false, '2019-05-20 00:00:00', '2019-05-27 00:00:00', '2019-06-01 00:00:00', '2020-06-01 00:00:00', '2019-05-20 00:00:00', '2019-05-21 00:00:00'),
    ('c-lease-5', 1, 'BAIL-2026-000005', 'LEASE_AGREEMENT', 'SIGNED', 'https://s.example/c5.html', '4444444444444444444444444444444444444444444444444444444444444444', 12, true, UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 8 DAY, UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 1 DAY, UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 1 DAY, UTC_TIMESTAMP() - INTERVAL 1 DAY, '2024-01-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 1 DAY),
    ('c-lease-6', 1, 'BAIL-2026-000006', 'LEASE_AGREEMENT', 'SIGNED', 'https://s.example/c6.html', '5555555555555555555555555555555555555555555555555555555555555555', 12, true, UTC_TIMESTAMP() - INTERVAL 12 MONTH + INTERVAL 19 DAY, UTC_TIMESTAMP() + INTERVAL 19 DAY, UTC_TIMESTAMP() - INTERVAL 12 MONTH + INTERVAL 20 DAY, UTC_TIMESTAMP() + INTERVAL 20 DAY, '2025-01-01 00:00:00', UTC_TIMESTAMP() - INTERVAL 12 MONTH + INTERVAL 20 DAY);

INSERT INTO T_CONTRACT_PARTY(id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed, ip_address, user_agent, signed_at, signature_salt, signature_hash) VALUES
    ('cp-owner-1', 1, 'c-lease-1', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.1', 'Mozilla/5.0', '2026-01-05 10:00:00', '11111111111111111111111111111111', 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa'),
    ('cp-renter-1', 1, 'c-lease-1', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-agent-1', 1, 'c-lease-1', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-owner-2', 1, 'c-lease-2', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-renter-2', 1, 'c-lease-2', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-agent-2', 1, 'c-lease-2', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-owner-3', 1, 'c-lease-3', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-renter-3', 1, 'c-lease-3', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-agent-3', 1, 'c-lease-3', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-owner-4', 1, 'c-lease-4', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.4', 'Mozilla/5.0', '2019-05-21 10:00:00', '44444444444444444444444444444444', 'dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd'),
    ('cp-renter-4', 1, 'c-lease-4', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, true, '10.0.0.5', 'Mozilla/5.0', '2019-05-21 11:00:00', '55555555555555555555555555555555', 'eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee'),
    ('cp-agent-4', 1, 'c-lease-4', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-owner-5', 1, 'c-lease-5', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.6', 'Mozilla/5.0', UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 1 DAY, '66666666666666666666666666666666', 'ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff'),
    ('cp-renter-5', 1, 'c-lease-5', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, true, '10.0.0.7', 'Mozilla/5.0', UTC_TIMESTAMP() - INTERVAL 12 MONTH - INTERVAL 1 DAY, '77777777777777777777777777777777', '1212121212121212121212121212121212121212121212121212121212121212'),
    ('cp-agent-5', 1, 'c-lease-5', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL),
    ('cp-owner-6', 1, 'c-lease-6', 100, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.8', 'Mozilla/5.0', UTC_TIMESTAMP() - INTERVAL 12 MONTH + INTERVAL 20 DAY, '88888888888888888888888888888888', '3434343434343434343434343434343434343434343434343434343434343434'),
    ('cp-renter-6', 1, 'c-lease-6', 101, 'RENTER', 'Synthetic Renter', 'renter@example.com', true, true, '10.0.0.9', 'Mozilla/5.0', UTC_TIMESTAMP() - INTERVAL 12 MONTH + INTERVAL 20 DAY, '99999999999999999999999999999999', '5656565656565656565656565656565656565656565656565656565656565656'),
    ('cp-agent-6', 1, 'c-lease-6', 200, 'AGENT', 'Serge Ngono', 'agent@example.com', false, false, NULL, NULL, NULL, NULL, NULL);

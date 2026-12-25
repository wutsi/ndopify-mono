INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 11 is the mandate's agent (party 200), 12 the customer (party 100), 13 another agent (party 300),
-- 14 a party on no contract (party 400), 15 the co-signing guarantor of c-9 (party 500)
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe'),
    (400, 1, 'other@example.com', 'Other', 'Party'),
    (500, 1, 'guarantor@example.com', 'Guar', 'Antor');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'kim.possible@gmail.com', false, '2024-05-20 00:00:00'),
    (12, 'ray.sponsible@gmail.com', false, '2024-05-20 00:00:00'),
    (13, 'john.doe@gmail.com', false, '2024-05-20 00:00:00'),
    (14, 'other@example.com', false, '2024-05-20 00:00:00'),
    (15, 'guarantor@example.com', false, '2024-05-20 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 200, false),
    (12, 1, 12, 100, false),
    (13, 1, 13, 300, false),
    (14, 1, 14, 400, false),
    (15, 1, 15, 500, false);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201);

-- c-1: signed, auto-renewal on, end date in the future, mandate APPROVED (stoppable)
-- c-2: signed, auto-renewal on, end date past   c-3: signed, auto-renewal off
-- c-4: PENDING_SIGNATURE, auto-renewal on       c-5: CANCELLED, auto-renewal on
-- c-6: signed, auto-renewal on, mandate CLOSED  c-7: signed, auto-renewal on, mandate CANCELLED
-- c-8: tenant 2's signed contract with auto-renewal on, invisible to tenant 1
-- c-9: signed, auto-renewal on, mandate APPROVED with two signing parties (cp-9 and cp-10)
-- Every contract except c-8 is the APPROVED mandate of agent 20 (user 11's party 200), so the PARTNER_CENTRAL caller
-- passes the access check on c-1..c-7 and c-9 and the 409 refusals come from the stop rules, not from
-- CONTRACT_ACCESS_DENIED.
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, content_url, content_hash, signed_content_url, duration_months, auto_renewal, valid_from, valid_until, created_at, signed_at) VALUES
    ('c-1', 1, 'MNDT-2026-000001', 'SEARCH', 'SIGNED', 'https://cdn.ndopify.com/contracts/c-1.html', '1111111111111111111111111111111111111111111111111111111111111111', 'https://cdn.ndopify.com/contracts/c-1.pdf', 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-2', 1, 'MNDT-2026-000002', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2020-01-01 00:00:00', '2020-06-01 00:00:00', '2020-01-01 00:00:00', '2020-01-01 00:00:00'),
    ('c-3', 1, 'MNDT-2026-000003', 'SEARCH', 'SIGNED', null, null, null, 6, false, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-4', 1, 'MNDT-2026-000004', 'SEARCH', 'PENDING_SIGNATURE', null, null, null, 6, true, null, null, '2026-09-01 00:00:00', null),
    ('c-5', 1, 'MNDT-2026-000005', 'SEARCH', 'CANCELLED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-6', 1, 'MNDT-2026-000006', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-7', 1, 'MNDT-2026-000007', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-8', 2, 'MNDT-2026-000008', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00'),
    ('c-9', 1, 'MNDT-2026-000009', 'SEARCH', 'SIGNED', null, null, null, 6, true, '2026-09-01 00:00:00', '2099-06-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00');

INSERT INTO T_CONTRACT_PARTY(id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed) VALUES
    ('cp-1', 1, 'c-1', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-2', 1, 'c-1', 200, 'AGENT', 'Kim Possible', 'kim.possible@gmail.com', false, false),
    ('cp-3', 1, 'c-2', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-4', 1, 'c-3', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-5', 1, 'c-4', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, false),
    ('cp-6', 1, 'c-5', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-7', 1, 'c-6', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-8', 1, 'c-7', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-9', 1, 'c-9', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, true),
    ('cp-10', 1, 'c-9', 500, 'GUARANTOR', 'Guar Antor', 'guarantor@example.com', true, true),
    ('cp-11', 1, 'c-9', 200, 'AGENT', 'Kim Possible', 'kim.possible@gmail.com', false, false);

INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, contract_id, status, mandate_type, listing_type, city_id, property_type, price, price_periodicity_type, currency_code, created_at, modified_at, approved_at, closed_at) VALUES
    (1, 1, 10, 20, 'c-1', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
    (2, 1, 10, 20, 'c-2', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
    (3, 1, 10, 20, 'c-3', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
    (4, 1, 10, 20, 'c-4', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
    (5, 1, 10, 20, 'c-5', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null),
    (6, 1, 10, 20, 'c-6', 'CLOSED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-12-01 00:00:00'),
    (7, 1, 10, 20, 'c-7', 'CANCELLED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-12-01 00:00:00'),
    (9, 1, 10, 20, 'c-9', 'APPROVED', 'SEARCH', 'RENTAL', 2370201, 'APARTMENT', 150000, 'MONTHLY', 'XAF', '2026-09-01 00:00:00', '2026-09-01 00:00:00', '2026-09-01 00:00:00', null);

-- Tenant 1 is the TEST Tenant: its Partner Central and E-signature portal URLs are pinned by the QA sign-in command
-- test; tenant 2 is another tenant for the cross-tenant refusal.
INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code, partner_central_url, e_signature_portal_url) VALUES
    (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'https://ndopify-partner-central-test.example', 'https://ndopify-esignature-test.example'),
    (2, true, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', NULL, NULL);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- contract-party: Marc Locataire (fictif), the Customer who signs (user 41 / party 141 / customer 41 / membership 41)
-- busy-agent: Brigitte Occupée (fictif), a Partner Central Agent only (user 42 / party 142 / membership 42)
-- party 100: another customer, the co-party of c-1 and the only party of c-2
INSERT INTO T_USER(id, email, deleted) VALUES
    (41, 'contract-party@qa.invalid', false),
    (42, 'busy-agent@qa.invalid', false);

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES
    (141, 1, 'contract-party@qa.invalid', 'Marc', 'Locataire (fictif)', 'PENDING_VERIFICATION'),
    (142, 1, 'busy-agent@qa.invalid', 'Brigitte', 'Occupée (fictif)', 'VERIFIED'),
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible', null);

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (41, 1, 141, '+237699000004');

INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id, deleted) VALUES
    (41, 1, 41, 141, false),
    (42, 1, 42, 142, false);

-- application 3 is partner-central, application 4 is e-signature (V1_3); no role
INSERT INTO T_USER_APPLICATION(id, membership_id, application_id) VALUES
    (4301, 41, 4),
    (4302, 42, 3);

-- The contract-party address already counts as confirmed: hash-only, as EmailAddress.hash stores it
INSERT INTO T_CONFIRMED_EMAIL(email_hash, confirmed_at) VALUES
    (SHA2(LOWER(TRIM('contract-party@qa.invalid')), 256), NOW());

-- c-1: cp-41 (the QA persona's own contract party) and cp-11 (party 100) both still to sign
-- c-2: cp-21 (party 100) to sign
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, content_url, content_hash, duration_months, signature_deadline, created_at) VALUES
    ('c-1', 1, 'MNDT-2026-000001', 'SEARCH', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/contracts/c-1.pdf', '1111111111111111111111111111111111111111111111111111111111111111', 6, '2099-06-01 00:00:00', '2026-01-01 00:00:00'),
    ('c-2', 1, 'MNDT-2026-000002', 'SEARCH', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/contracts/c-2.pdf', '1111111111111111111111111111111111111111111111111111111111111111', 6, '2099-06-01 00:00:00', '2026-01-01 00:00:00');

INSERT INTO T_CONTRACT_PARTY(id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed) VALUES
    ('cp-41', 1, 'c-1', 141, 'MANDATOR', 'Marc Locataire (fictif)', 'contract-party@qa.invalid', true, false),
    ('cp-11', 1, 'c-1', 100, 'GUARANTOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, false),
    ('cp-21', 1, 'c-2', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, false);

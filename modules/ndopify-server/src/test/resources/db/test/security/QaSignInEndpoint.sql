-- Tenant 1 is the TEST Tenant, its Partner Central URL pinned by the QA sign-in command test; tenant 2 is another
-- tenant for the cross-tenant refusal.
INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code, partner_central_url) VALUES
    (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'https://ndopify-partner-central-test.example'),
    (2, true, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', NULL);

-- The reserved cities of the QA persona Agents
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (9520001, NULL, 'CITY', 'CM', 'Ville Test Occupée', 'Ville-Test-Occupee'),
    (9520002, NULL, 'CITY', 'CM', 'Ville Test Nouvelle', 'Ville-Test-Nouvelle');

INSERT INTO T_USER(id, email, deleted) VALUES
    (1001, 'busy-agent@qa.invalid', false),
    (1002, 'new-agent@qa.invalid', false),
    (1003, 'rejected-agent@qa.invalid', false),
    (1004, 'buyer@qa.invalid', false),
    (1005, 'second-agent@qa.invalid', false);

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES
    (1101, 1, 'busy-agent@qa.invalid', 'Brigitte', 'Occupée (fictif)', 'VERIFIED'),
    (1102, 1, 'new-agent@qa.invalid', 'Nadine', 'Nouvelle (fictif)', 'VERIFIED'),
    (1103, 1, 'rejected-agent@qa.invalid', 'Rémi', 'Refusé (fictif)', 'REJECTED'),
    (1104, 1, 'buyer@qa.invalid', 'Awa', 'Acheteur (fictif)', 'PENDING_VERIFICATION'),
    (1105, 1, 'second-agent@qa.invalid', 'Claire', 'Partagée (fictif)', 'VERIFIED');

INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id, deleted) VALUES
    (1201, 1, 1001, 1101, false),
    (1202, 1, 1002, 1102, false),
    (1203, 1, 1003, 1103, false),
    (1204, 1, 1004, 1104, false),
    (1205, 1, 1005, 1105, false);

-- application 3 is partner-central, application 4 is e-signature (V1_3)
INSERT INTO T_USER_APPLICATION(id, membership_id, application_id) VALUES
    (1301, 1201, 3),
    (1302, 1202, 3),
    (1303, 1203, 3),
    (1304, 1204, 4),
    (1305, 1205, 3);

INSERT INTO T_AGENT (
    id, tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at
) VALUES
    (1401, 1, 1101, '+237699000003', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW()),
    (1402, 1, 1102, '+237699000001', 'INDEPENDANT', 'NOVICE', 9520002, NOW()),
    (1403, 1, 1103, '+237699000002', 'INDEPENDANT', 'NOVICE', 9520001, NULL),
    (1404, 1, 1105, '+237699000006', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW());

INSERT INTO T_KYC_CASE(id, tenant_id, party_id, status, error_code) VALUES
    ('qa-kyc-busy-agent', 1, 1101, 'VERIFIED', NULL),
    ('qa-kyc-new-agent', 1, 1102, 'VERIFIED', NULL),
    ('qa-kyc-rejected-agent', 1, 1103, 'REJECTED', 'IDENTIFICATION_REJECTED'),
    ('qa-kyc-second-agent', 1, 1105, 'VERIFIED', NULL);

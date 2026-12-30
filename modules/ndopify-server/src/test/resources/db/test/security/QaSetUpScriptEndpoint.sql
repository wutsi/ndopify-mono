-- Tenant 1 is the TEST Tenant: its Partner Central and E-signature portal URLs are pinned by the QA data commands'
-- tests; tenant 2 is another tenant for the cross-tenant refusal.
INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code, partner_central_url, e_signature_portal_url) VALUES
    (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'https://ndopify-partner-central-test.example', 'https://ndopify-esignature-test.example'),
    (2, true, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', NULL, NULL);

-- The two reserved cities and their neighbourhoods, as the TEST seed creates them
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (9520001, NULL, 'CITY', 'CM', 'Ville Test Occupée', 'Ville-Test-Occupee'),
    (9520002, NULL, 'CITY', 'CM', 'Ville Test Nouvelle', 'Ville-Test-Nouvelle'),
    (9520011, 9520001, 'NEIGHBORHOOD', 'CM', 'Quartier Test Occupé 1', 'Quartier-Test-Occupe-1'),
    (9520012, 9520001, 'NEIGHBORHOOD', 'CM', 'Quartier Test Occupé 2', 'Quartier-Test-Occupe-2'),
    (9520021, 9520002, 'NEIGHBORHOOD', 'CM', 'Quartier Test Nouveau', 'Quartier-Test-Nouveau');

-- The six QA personas: contract-party (user 41 / party 141 / customer 41), buyer (user 45 / party 145 /
-- customer 42) and the four Agents busy-agent (42 / 142 / agent 1401), new-agent (43 / 143 / 1402),
-- rejected-agent (44 / 144 / 1403) and second-agent (46 / 146 / 1404)
INSERT INTO T_USER(id, email, deleted) VALUES
    (41, 'contract-party@qa.invalid', false),
    (42, 'busy-agent@qa.invalid', false),
    (43, 'new-agent@qa.invalid', false),
    (44, 'rejected-agent@qa.invalid', false),
    (45, 'buyer@qa.invalid', false),
    (46, 'second-agent@qa.invalid', false);

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES
    (141, 1, 'contract-party@qa.invalid', 'Marc', 'Locataire (fictif)', 'PENDING_VERIFICATION'),
    (142, 1, 'busy-agent@qa.invalid', 'Brigitte', 'Occupée (fictif)', 'VERIFIED'),
    (143, 1, 'new-agent@qa.invalid', 'Nadine', 'Nouvelle (fictif)', 'VERIFIED'),
    (144, 1, 'rejected-agent@qa.invalid', 'Rémi', 'Refusé (fictif)', 'REJECTED'),
    (145, 1, 'buyer@qa.invalid', 'Awa', 'Acheteur (fictif)', 'PENDING_VERIFICATION'),
    (146, 1, 'second-agent@qa.invalid', 'Claire', 'Partagée (fictif)', 'VERIFIED');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (41, 1, 141, '+237699000004'),
    (42, 1, 145, '+237699000005');

INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id, party_id, deleted) VALUES
    (41, 1, 41, 141, false),
    (42, 1, 42, 142, false),
    (43, 1, 43, 143, false),
    (44, 1, 44, 144, false),
    (45, 1, 45, 145, false),
    (46, 1, 46, 146, false);

-- application 3 is partner-central, application 4 is e-signature (V1_3); no role
INSERT INTO T_USER_APPLICATION(id, membership_id, application_id) VALUES
    (4301, 41, 4),
    (4302, 42, 3),
    (4303, 43, 3),
    (4304, 44, 3),
    (4305, 45, 4),
    (4306, 46, 3);

INSERT INTO T_AGENT(id, tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at) VALUES
    (1401, 1, 142, '+237699000003', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW()),
    (1402, 1, 143, '+237699000001', 'INDEPENDANT', 'NOVICE', 9520002, NOW()),
    (1403, 1, 144, '+237699000002', 'INDEPENDANT', 'NOVICE', 9520001, NULL),
    (1404, 1, 146, '+237699000006', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW());

INSERT INTO T_AGENT_NEIGHBORHOOD(agent_id, neighborhood_id) VALUES
    (1401, 9520011),
    (1401, 9520012),
    (1402, 9520021),
    (1403, 9520011),
    (1404, 9520011),
    (1404, 9520012);

-- The contract-party and buyer addresses already count as confirmed: hash-only, as EmailAddress.hash stores it
INSERT INTO T_CONFIRMED_EMAIL(email_hash, confirmed_at) VALUES
    (SHA2(LOWER(TRIM('contract-party@qa.invalid')), 256), NOW()),
    (SHA2(LOWER(TRIM('buyer@qa.invalid')), 256), NOW());

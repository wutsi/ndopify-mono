-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (111, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status, created_at, modified_at) VALUES
    (200, 1, 'agent.one@example.test', 'Agent', 'One', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (300, 1, 'agent.two@example.test', 'Agent', 'Two', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (900, 2, 'agent.other@example.test', 'Agent', 'Other', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, created_at, modified_at) VALUES
    (20, 1, 200, 2370201, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (30, 1, 300, 2370201, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 900, 2370201, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_ONBOARDING_DRAFT(id, tenant_id, agent_id, step, created_at, modified_at) VALUES
    (10, 1, 20, 'RECAP', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (11, 1, 30, 'PHOTOS', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 90, 'RECAP', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

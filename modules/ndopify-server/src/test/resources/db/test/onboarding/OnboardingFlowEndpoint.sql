-- Tenants referenced by the tenant-scoped rows below: only tenant 1 has a Partner Central URL; tenant 1 keeps
-- the default 48 h onboarding draft window, tenant 2 configures 24 h
INSERT INTO T_TENANT(
    id, name, domain_name, locales, country_code, currency_code, currency_symbol,
    date_format, time_zone, partner_central_url, onboarding_draft_ttl_hours
) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', 'https://npc.example', 48),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', NULL, 24);

-- Reference data shared by both tenants: Yaoundé and Douala with their neighbourhoods, plus other CM cities
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name, population) VALUES
    (237, NULL, 'COUNTRY', 'CM', 'Cameroun', 'Cameroun', NULL),
    (2370101, 237, 'CITY', 'CM', 'Yaoundé', 'Yaounde', 2538000),
    (2370201, 237, 'CITY', 'CM', 'Douala', 'Douala', 2768000),
    (2370301, 237, 'CITY', 'CM', 'Bamenda', 'Bamenda', 393000),
    (2370302, 237, 'CITY', 'CM', 'Bafoussam', 'Bafoussam', 290000),
    (2370303, 237, 'CITY', 'CM', 'Kribi', 'Kribi', 60000),
    (237010101, 2370101, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos', NULL),
    (237010102, 2370101, 'NEIGHBORHOOD', 'CM', 'Biyem-Assi', 'Biyem-Assi', NULL),
    (237010103, 2370101, 'NEIGHBORHOOD', 'CM', 'Nlongkak', 'Nlongkak', NULL),
    (237010104, 2370101, 'NEIGHBORHOOD', 'CM', 'Anguissa', 'Anguissa', NULL),
    (237010105, 2370101, 'NEIGHBORHOOD', 'CM', 'Ekié', 'Ekie', NULL),
    (237010106, 2370101, 'NEIGHBORHOOD', 'CM', 'Ekoudou', 'Ekoudou', NULL),
    (237010107, 2370101, 'NEIGHBORHOOD', 'CM', 'Ekounou', 'Ekounou', NULL),
    (237010108, 2370101, 'NEIGHBORHOOD', 'CM', 'Ekoumdoum', 'Ekoumdoum', NULL),
    (237010109, 2370101, 'NEIGHBORHOOD', 'CM', 'Mvog-Mbi', 'Mvog-Mbi', NULL),
    (237020101, 2370201, 'NEIGHBORHOOD', 'CM', 'Akwa', 'Akwa', NULL),
    (237020102, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonanjo', 'Bonanjo', NULL),
    (237020103, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonapriso', 'Bonapriso', NULL),
    (237020104, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonamoussadi', 'Bonamoussadi', NULL),
    (237020105, 2370201, 'NEIGHBORHOOD', 'CM', 'Deïdo', 'Deido', NULL);

-- 200: tenant 1 verified agent 20, 201: tenant 1 unverified agent 21, 300: tenant 1 existing owner,
-- 900: tenant 2 verified agent 90, 901: tenant 2 unverified agent 91
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status, created_at, modified_at) VALUES
    (200, 1, 'aicha.agent@exemple.test', 'Aïcha', 'T.', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (201, 1, 'agent.unverified@exemple.test', 'Agent', 'Unverified', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (300, 1, 'owner.existing@exemple.test', 'Propriétaire', 'Existant', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (900, 2, 'agent.other@exemple.test', 'Agent', 'Other', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (901, 2, 'agent.other.unverified@exemple.test', 'Agent', 'Other Unverified', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, created_at, modified_at) VALUES
    (20, 1, 200, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (21, 1, 201, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 900, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (91, 2, 901, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT_NEIGHBORHOOD(agent_id, neighborhood_id) VALUES
    (20, 237010101),
    (20, 237010102),
    (20, 237010103),
    (90, 237010101),
    (90, 237010102),
    (90, 237010103);

-- Chats linked to the bot: 1000 is agent 20 (tenant 1), 1001 is unverified agent 21 (tenant 1),
-- 2000 is agent 90 (tenant 2), 2001 is unverified agent 91 (tenant 2, no Partner Central URL)
INSERT INTO T_AGENT_TELEGRAM(tenant_id, agent_id, chat_id, linked_at) VALUES
    (1, 20, 1000, '2024-06-10 00:00:00'),
    (1, 21, 1001, '2024-06-10 00:00:00'),
    (2, 90, 2000, '2024-06-10 00:00:00'),
    (2, 91, 2001, '2024-06-10 00:00:00');

-- Tenant 1's existing party + customer, reused when the owner e-mail matches
INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (30, 1, 300);

-- Tenants: only tenant 1 has a Partner Central URL; both use the configured system-wide onboarding TTL (48 h)
INSERT INTO T_TENANT(
    id, name, domain_name, locales, country_code, currency_code, currency_symbol,
    date_format, time_zone, partner_central_url
) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', 'https://npc.example'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', NULL);

-- Reference data: Yaoundé (Bastos, Biyem-Assi, Nlongkak) and Douala (Bonapriso) with their centers
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name, population, latitude, longitude) VALUES
    (237, NULL, 'COUNTRY', 'CM', 'Cameroun', 'Cameroun', NULL, NULL, NULL),
    (2370101, 237, 'CITY', 'CM', 'Yaoundé', 'Yaounde', 2538000, 3.8667, 11.5167),
    (2370201, 237, 'CITY', 'CM', 'Douala', 'Douala', 2768000, 4.0511, 9.7679),
    (237010101, 2370101, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos', NULL, 3.8925, 11.5114),
    (237010102, 2370101, 'NEIGHBORHOOD', 'CM', 'Biyem-Assi', 'Biyem-Assi', NULL, 3.8480, 11.4990),
    (237010103, 2370101, 'NEIGHBORHOOD', 'CM', 'Nlongkak', 'Nlongkak', NULL, 3.8830, 11.5220),
    (237020103, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonapriso', 'Bonapriso', NULL, 4.0471, 9.7032);

-- Tenant 1 agents 20 (three drafts + one published), 21 (unverified), 22 (sole draft), 23 (no drafts), 30 (other
-- agent); tenant 2 agents 90 (one draft), 91 (unverified), 92 (no drafts). Owners are synthetic .test people.
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status, created_at, modified_at) VALUES
    (200, 1, 'aicha.agent@exemple.test', 'Aïcha', 'T.', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (201, 1, 'agent.unverified@exemple.test', 'Agent', 'Unverified', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (202, 1, 'agent.sole@exemple.test', 'Agent', 'Sole', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (203, 1, 'agent.empty@exemple.test', 'Agent', 'Empty', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (204, 1, 'agent.other@exemple.test', 'Agent', 'Autre', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (500, 1, 'etienne.nkoulou@exemple.test', 'Étienne', 'Nkoulou', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (501, 1, 'chantal.mbarga@exemple.test', 'Chantal', 'Mbarga', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (502, 1, 'mireille.ebongue@exemple.test', 'Mireille', 'Ebongue', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (503, 1, 'proprietaire.unique@exemple.test', 'Propriétaire', 'Unique', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (504, 1, 'proprietaire.autre@exemple.test', 'Propriétaire', 'Autre', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (900, 2, 'agent.other@exemple.test', 'Agent', 'Other', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (901, 2, 'agent.other.unverified@exemple.test', 'Agent', 'Other Unverified', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (902, 2, 'agent.other.empty@exemple.test', 'Agent', 'Other Empty', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (930, 2, 'client.autre@exemple.test', 'Client', 'Autre', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, created_at, modified_at) VALUES
    (20, 1, 200, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (21, 1, 201, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (22, 1, 202, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (23, 1, 203, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (30, 1, 204, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 900, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (91, 2, 901, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (92, 2, 902, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT_NEIGHBORHOOD(agent_id, neighborhood_id) VALUES
    (20, 237010101),
    (20, 237010102),
    (20, 237010103),
    (22, 237010101),
    (90, 237010101),
    (90, 237010102),
    (90, 237010103);

-- Chats: 1000 agent 20, 1001 unverified agent 21, 1002 sole-draft agent 22, 1003 empty agent 23,
-- 2000 agent 90, 2001 unverified agent 91, 2002 empty agent 92
INSERT INTO T_AGENT_TELEGRAM(tenant_id, agent_id, chat_id, linked_at) VALUES
    (1, 20, 1000, '2024-06-10 00:00:00'),
    (1, 21, 1001, '2024-06-10 00:00:00'),
    (1, 22, 1002, '2024-06-10 00:00:00'),
    (1, 23, 1003, '2024-06-10 00:00:00'),
    (2, 90, 2000, '2024-06-10 00:00:00'),
    (2, 91, 2001, '2024-06-10 00:00:00'),
    (2, 92, 2002, '2024-06-10 00:00:00');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (503, 1, 500),
    (508, 1, 501),
    (597, 1, 502),
    (530, 1, 503),
    (520, 1, 504),
    (930, 2, 930);

INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, city_id, status, mandate_type, listing_type,
    property_category, property_type, price, currency_code, price_periodicity_type, created_at, modified_at
) VALUES
    (203, 1, 503, 20, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 150000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (204, 1, 503, 20, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (208, 1, 508, 20, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 175000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (197, 1, 597, 20, 2370201, 'APPROVED', 'LISTING', 'SALE', 'RESIDENTIAL', 'HOUSE', 45000000, 'XAF', 'NONE', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (209, 1, 520, 30, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 120000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (210, 1, 530, 22, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'STUDIO', 90000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (900, 2, 930, 90, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 200000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00');

-- 1001/1002: similar Bastos apartments without positions, 1003: positioned Bonapriso house sale,
-- 1004: published (not offered), 1005: another agent's draft, 1006: sole draft of agent 22, 900: tenant 2 draft
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    latitude, longitude, property_type, price, currency_code, price_periodicity_type, created_at, modified_at
) VALUES
    (1001, 1, 0, 203, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 150000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1002, 1, 0, 208, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 175000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1003, 1, 0, 197, 20, 'RESIDENTIAL', 'SALE', 'DRAFT', 2370201, 237020103, 4.0471, 9.7032, 'HOUSE', 45000000, 'XAF', 'NONE', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1004, 1, 0, 204, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370101, 237010101, NULL, NULL, 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1005, 1, 0, 209, 30, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 120000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1006, 1, 0, 210, 22, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'STUDIO', 90000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (900, 2, 0, 900, 90, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 200000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00');

-- Listing photos: 1001 has 2 (one VERIFIED and one PENDING_VERIFICATION), 1002 none, 1003 twenty (mixed statuses),
-- 1004/1005/1006/900 one each. Every status counts toward the 20-photo cap.
INSERT INTO T_LISTING_IMAGE(
    tenant_id, listing_id, path, url, mime_type, status, kind, created_at, modified_at
) VALUES
    (1, 1001, 'listings/1001/images/100100000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1001/images/100100000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1001, 'listings/1001/images/100100000002-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1001/images/100100000002-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000002-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000002-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000003-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000003-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000004-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000004-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000005-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000005-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000006-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000006-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000007-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000007-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000008-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000008-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000009-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000009-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000010-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000010-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000011-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000011-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000012-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000012-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000013-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000013-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000014-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000014-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000015-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000015-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000016-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000016-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000017-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000017-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000018-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000018-0000-4000-8000-000000000000.png', 'image/png', 'REJECTED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000019-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000019-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1003, 'listings/1003/images/100300000020-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1003/images/100300000020-0000-4000-8000-000000000000.png', 'image/png', 'PENDING_VERIFICATION', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1004, 'listings/1004/images/100400000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1004/images/100400000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1005, 'listings/1005/images/100500000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1005/images/100500000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1, 1006, 'listings/1006/images/100600000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/1006/images/100600000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (2, 900, 'listings/900/images/090000000001-0000-4000-8000-000000000000.png', 'https://cdn.example.test/listings/900/images/090000000001-0000-4000-8000-000000000000.png', 'image/png', 'VERIFIED', 'PHOTO', '2026-12-18 09:00:00', '2026-12-18 09:00:00');

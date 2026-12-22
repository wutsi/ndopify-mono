-- Tenants: 1 Ndopify with a Partner Central URL, 2 Other without one, 3 Tenance with its own URL
INSERT INTO T_TENANT(
    id, name, domain_name, locales, country_code, currency_code, currency_symbol,
    date_format, time_zone, partner_central_url
) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', 'https://npc.example'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', NULL),
    (3, 'Tenance', 'tenance.localhost', 'fr-CM, en-CM', 'CM', 'XAF', 'FCFA', 'dd MMM yyyy', 'Africa/Douala', 'https://tenant3.example');

-- Reference data: Yaoundé (Bastos, Biyem-Assi, Nlongkak) and Douala (Bonapriso, Bonamoussadi, Akwa)
INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name, population, latitude, longitude) VALUES
    (237, NULL, 'COUNTRY', 'CM', 'Cameroun', 'Cameroun', NULL, NULL, NULL),
    (2370101, 237, 'CITY', 'CM', 'Yaoundé', 'Yaounde', 2538000, 3.8667, 11.5167),
    (2370201, 237, 'CITY', 'CM', 'Douala', 'Douala', 2768000, 4.0511, 9.7679),
    (237010101, 2370101, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos', NULL, 3.8925, 11.5114),
    (237010102, 2370101, 'NEIGHBORHOOD', 'CM', 'Biyem-Assi', 'Biyem-Assi', NULL, 3.8480, 11.4990),
    (237010103, 2370101, 'NEIGHBORHOOD', 'CM', 'Nlongkak', 'Nlongkak', NULL, 3.8830, 11.5220),
    (237020103, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonapriso', 'Bonapriso', NULL, 4.0471, 9.7032),
    (237020104, 2370201, 'NEIGHBORHOOD', 'CM', 'Bonamoussadi', 'Bonamoussadi', NULL, 4.0960, 9.7490),
    (237020105, 2370201, 'NEIGHBORHOOD', 'CM', 'Akwa', 'Akwa', NULL, 4.0510, 9.7100);

-- Tenant 1 agents 20 (Aïcha T.), 21 (unverified), 22 (Agent Few), 23 (Agent Empty) and 30 (Agent Autre);
-- tenant 2 agent 90; tenant 3 agent 91. Customers are synthetic .test people.
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status, created_at, modified_at) VALUES
    (200, 1, 'aicha.agent@exemple.test', 'Aïcha', 'T.', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (201, 1, 'agent.unverified@exemple.test', 'Agent', 'Unverified', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (202, 1, 'agent.few@exemple.test', 'Agent', 'Few', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (203, 1, 'agent.empty@exemple.test', 'Agent', 'Empty', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (204, 1, 'agent.autre@exemple.test', 'Agent', 'Autre', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (503, 1, 'etienne.nkoulou@exemple.test', 'Étienne', 'Nkoulou', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (508, 1, 'chantal.mbarga@exemple.test', 'Chantal', 'Mbarga', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (597, 1, 'mireille.ebongue@exemple.test', 'Mireille', 'Ebongue', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (514, 1, 'sandrine.atangana@exemple.test', 'Sandrine', 'Atangana', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (515, 1, 'boris.talla@exemple.test', 'Boris', 'Talla', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (516, 1, 'josiane.fotso@exemple.test', 'Josiane', 'Fotso', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (517, 1, 'landry.kamga@exemple.test', 'Landry', 'Kamga', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (900, 2, 'agent.other@exemple.test', 'Agent', 'Other', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (930, 2, 'client.autre@exemple.test', 'Client', 'Autre', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (910, 3, 'agent.tenance@exemple.test', 'Agent', 'Tenance', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (950, 3, 'awa.ngo@exemple.test', 'Awa', 'Ngo', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, created_at, modified_at) VALUES
    (20, 1, 200, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (21, 1, 201, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (22, 1, 202, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (23, 1, 203, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (30, 1, 204, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 900, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (91, 3, 910, 2370101, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT_NEIGHBORHOOD(agent_id, neighborhood_id) VALUES
    (20, 237010101),
    (20, 237010102),
    (20, 237010103),
    (22, 237010101);

-- Chats: 1000 agent 20, 1001 unverified agent 21, 1002 agent 22, 1003 agent 23, 2000 tenant-2 agent 90,
-- 3000 tenant-3 agent 91
INSERT INTO T_AGENT_TELEGRAM(tenant_id, agent_id, chat_id, linked_at) VALUES
    (1, 20, 1000, '2024-06-10 00:00:00'),
    (1, 21, 1001, '2024-06-10 00:00:00'),
    (1, 22, 1002, '2024-06-10 00:00:00'),
    (1, 23, 1003, '2024-06-10 00:00:00'),
    (2, 90, 2000, '2024-06-10 00:00:00'),
    (3, 91, 3000, '2024-06-10 00:00:00');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (503, 1, 503),
    (508, 1, 508),
    (597, 1, 597),
    (514, 1, 514),
    (515, 1, 515),
    (516, 1, 516),
    (517, 1, 517),
    (930, 2, 930),
    (950, 3, 950);

-- Agent 20's seven open mandates, newest first (203 and 208 share created_at; ties break by descending id);
-- 204-207 are closed/cancelled/not-yet-open and 209 belongs to agent 30. Agent 22 has three open (301-303),
-- agent 23 has only closed 310; tenant 2's 900 and tenant 3's 950 are open.
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, city_id, status, mandate_type, listing_type,
    property_category, property_type, price, currency_code, price_periodicity_type, created_at, modified_at
) VALUES
    (216, 1, 514, 20, 2370101, 'ASSIGNED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 350000, 'XAF', 'MONTHLY', '2026-12-18 12:00:00', '2026-12-18 12:00:00'),
    (214, 1, 515, 20, 2370201, 'PENDING_APPROVAL', 'SEARCH', 'SALE', 'RESIDENTIAL', 'HOUSE', 60000000, 'XAF', 'NONE', '2026-12-18 11:00:00', '2026-12-18 11:00:00'),
    (208, 1, 508, 20, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 175000, 'XAF', 'MONTHLY', '2026-12-18 10:00:00', '2026-12-18 10:00:00'),
    (203, 1, 503, 20, 2370101, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 150000, 'XAF', 'MONTHLY', '2026-12-18 10:00:00', '2026-12-18 10:00:00'),
    (197, 1, 597, 20, 2370201, 'ASSIGNED', 'LISTING', 'SALE', 'RESIDENTIAL', 'HOUSE', 45000000, 'XAF', 'NONE', '2026-12-18 08:00:00', '2026-12-18 08:00:00'),
    (195, 1, 516, 20, 2370101, 'PENDING_APPROVAL', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 225000, 'XAF', 'MONTHLY', '2026-12-17 12:00:00', '2026-12-17 12:00:00'),
    (193, 1, 517, 20, 2370101, 'APPROVED', 'SEARCH', 'SALE', 'RESIDENTIAL', 'APARTMENT', 80000000, 'XAF', 'NONE', '2026-12-17 11:00:00', '2026-12-17 11:00:00'),
    (204, 1, 503, 20, 2370101, 'CLOSED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (205, 1, 503, 20, 2370101, 'CANCELLED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (206, 1, 503, 20, 2370101, 'PENDING_CONFIRMATION', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (207, 1, 503, 20, 2370101, 'PENDING_ASSIGNMENT', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 140000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (209, 1, 503, 30, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 120000, 'XAF', 'MONTHLY', '2026-12-18 13:00:00', '2026-12-18 13:00:00'),
    (301, 1, 514, 22, 2370101, 'ASSIGNED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 150000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (302, 1, 597, 22, 2370201, 'APPROVED', 'LISTING', 'SALE', 'RESIDENTIAL', 'HOUSE', 45000000, 'XAF', 'NONE', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (303, 1, 515, 22, 2370101, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 200000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (310, 1, 503, 23, 2370101, 'CLOSED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 100000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (900, 2, 930, 90, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 200000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (950, 3, 950, 91, 2370101, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 'APARTMENT', 200000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00');

INSERT INTO T_MANDATE_NEIGHBORHOOD(mandate_id, neighborhood_id) VALUES
    (216, 237010101),
    (216, 237010102),
    (216, 237010103),
    (214, 237020104),
    (214, 237020105),
    (208, 237010101),
    (203, 237010101),
    (197, 237020103),
    (195, 237010102),
    (193, 237010102),
    (193, 237010103),
    (301, 237010101),
    (302, 237020103),
    (303, 237010101),
    (900, 237010101),
    (950, 237010101);

-- Agent 20's draft listings for the mid-action checks (203 and 208)
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    latitude, longitude, property_type, price, currency_code, price_periodicity_type, created_at, modified_at
) VALUES
    (1001, 1, 0, 203, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 150000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00'),
    (1002, 1, 0, 208, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370101, 237010101, NULL, NULL, 'APARTMENT', 175000, 'XAF', 'MONTHLY', '2026-12-18 09:00:00', '2026-12-18 09:00:00');

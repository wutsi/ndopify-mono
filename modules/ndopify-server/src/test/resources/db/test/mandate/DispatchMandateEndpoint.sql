INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, partner_central_url) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'http://localhost:8081/partner-central'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', NULL);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

-- 100: customer   200: agent 20   300: agent 30   900: other tenant
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible', 'UNKNOWN'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible', 'VERIFIED'),
    (300, 1, 'john.doe@gmail.com', 'John', 'Doe', 'VERIFIED'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant', 'VERIFIED');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (90, 2, 900);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (30, 1, 300, 2370201),
    (90, 2, 900, 2370201);

-- 1: already offered   3: waiting   4: assigned to agent 20, so agent 30 is the idle one   5: waiting for too long
-- 11: 3 expired assignments   12: 2 expired assignments and 1 declined, under the limit   9: other tenant
-- 13: agent 30 declined, agent 20 let it expire once   14: agent 30 declined, agent 20 let it expire twice
-- (6 and 7 are inserted by `query count does not grow with the number of candidates`)
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, city_id, property_type,
    rooms, price, price_periodicity_type, currency_code, created_at, modified_at
) VALUES
    (1, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (3, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (4, 1, 10, 20, 'ASSIGNED', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (5, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', '2020-01-01 00:00:00', '2020-01-01 00:00:00'),
    (11, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (12, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (13, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (14, 1, 10, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW()),
    (9, 2, 90, null, 'PENDING_ASSIGNMENT', 'TENANT', 'SEARCH', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF', NOW(), NOW());

INSERT INTO T_ASSIGNMENT(id, tenant_id, mandate_id, agent_id, status, score, created_at, modified_at, expires_at) VALUES
    (1, 1, 1, 20, 'PENDING', 0.8, NOW(), NOW(), '2099-01-01 00:00:00'),
    (111, 1, 11, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (112, 1, 11, 30, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (113, 1, 11, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (121, 1, 12, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (122, 1, 12, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (123, 1, 12, 20, 'DECLINED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (131, 1, 13, 30, 'DECLINED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (132, 1, 13, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (141, 1, 14, 30, 'DECLINED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (142, 1, 14, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00'),
    (143, 1, 14, 20, 'EXPIRED', 0.8, NOW(), NOW(), '2020-01-01 00:00:00');

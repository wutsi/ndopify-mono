-- 24-hour interest nudge: one grouped e-mail per search, visits and ineligible listings excluded; the 48-hour job
-- ignores likes. Tenant 1 mandate 1 (Ray Sponsible / Kim Possible) has matches 1 (25 h) and 2 (2 h) due, sent in one
-- e-mail. Visited likes 3..8 (REQUESTED, CONFIRMED, CHECKED_IN, COMPLETED, EXPIRED, CANCELLED) are left out; 9 already
-- nudged; 10 listing rented; 12 mandate closed; 11 non-like (48-hour job only); 13 mandate 2's visited like.
-- Tenant 1 mandate 6 (Old Customer / Older Agent): match 41 due 3 days ago, nudged before mandate 1 (oldest first).
-- Tenant 2 mandate 4: match 21 due, its own e-mail. Tenant 3 mandate 5: match 31 inactive tenant, never processed.
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, partner_central_url, currency_code, monetary_format, active) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'https://partner.ndopify.com', 'XAF', '#,###,##0 FCFA', true),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'https://other.ndopify.com', 'XAF', '#,###,##0 FCFA', true),
    (3, 'Inactive', 'inactive.localhost', 'fr-CM, en-CM', 'CM', NULL, 'XAF', '#,###,##0 FCFA', false);

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (201, 1, 'lea.autre@gmail.com', 'Lea', 'Autre'),
    (102, 1, 'older.customer@gmail.com', 'Old', 'Customer'),
    (202, 1, 'older.agent@gmail.com', 'Older', 'Agent'),
    (120, 2, 'other.customer@gmail.com', 'Other', 'Customer'),
    (220, 2, 'other.agent@gmail.com', 'Other', 'Agent'),
    (130, 3, 'inactive.customer@gmail.com', 'In', 'Active'),
    (230, 3, 'inactive.agent@gmail.com', 'Ina', 'Agent');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id, whatsapp_number) VALUES
    (10, 1, 100, '+237600000001'),
    (11, 1, 102, NULL),
    (12, 2, 120, NULL),
    (13, 3, 130, NULL);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (21, 1, 201, 2370201),
    (24, 1, 202, 2370201),
    (22, 2, 220, 2370201),
    (23, 3, 230, 2370201);

INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id, price, currency_code) VALUES
    (1, 1, 10, 20, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (2, 1, 10, 21, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (3, 1, 10, 20, 'CLOSED',   'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (4, 2, 12, 22, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (6, 1, 11, 24, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (5, 3, 13, 23, 'APPROVED', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 250000, 'XAF'),
    (11, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (12, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 150000, 'XAF'),
    (13, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (14, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (15, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (16, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (17, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (18, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (19, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (20, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (21, 1, 10, 21, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (22, 1, 10, 20, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (23, 1, 10, 21, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (26, 1, 11, 24, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (24, 2, 12, 22, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF'),
    (25, 3, 13, 23, 'APPROVED', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 240000, 'XAF');

INSERT INTO T_LISTING(id, tenant_id, mandate_id, agent_id, property_category, listing_type, status, city_id, price, currency_code, title) VALUES
    (101, 1, 11, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Liked apartment'),
    (102, 1, 12, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 150000, 'XAF', 'Liked studio'),
    (103, 1, 13, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit requested'),
    (104, 1, 14, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit confirmed'),
    (105, 1, 15, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit checked in'),
    (106, 1, 16, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit completed'),
    (107, 1, 17, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit expired'),
    (108, 1, 18, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Visit cancelled'),
    (109, 1, 19, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Already nudged'),
    (110, 1, 20, 20, 'RESIDENTIAL', 'RENTAL', 'RENTED',    2370201, 240000, 'XAF', 'Rented listing'),
    (111, 1, 21, 21, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Non-like listing'),
    (112, 1, 22, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Closed search listing'),
    (113, 1, 23, 21, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Other search like'),
    (114, 1, 26, 24, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Older liked listing'),
    (201, 2, 24, 22, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Other tenant listing'),
    (301, 3, 25, 23, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 240000, 'XAF', 'Inactive listing');

INSERT INTO T_MATCH(id, tenant_id, mandate_id, listing_id, agent_id, status, score, listing_price, proposed_at, answered_at, interest_at, agent_visit_nudged_at) VALUES
    (1,  1, 1, 101, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 25 HOUR), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 25 HOUR), NULL),
    (2,  1, 1, 102, 20, 'ACCEPTED', 0.9, 150000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR),  DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 HOUR),  NULL),
    (3,  1, 1, 103, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (4,  1, 1, 104, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (5,  1, 1, 105, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (6,  1, 1, 106, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (7,  1, 1, 107, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (8,  1, 1, 108, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (9,  1, 1, 109, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 1 DAY)),
    (10, 1, 1, 110, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (11, 1, 2, 111, 21, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL,                                        NULL),
    (12, 1, 3, 112, 20, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (13, 1, 2, 113, 21, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (41, 1, 6, 114, 24, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 5 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (21, 2, 4, 201, 22, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL),
    (31, 3, 5, 301, 23, 'ACCEPTED', 0.9, 240000, DATE_SUB(UTC_TIMESTAMP(), INTERVAL 4 DAY), DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   DATE_SUB(UTC_TIMESTAMP(), INTERVAL 3 DAY),   NULL);

-- Visited likes (one per visit status, including closed ones) are always excluded from the 24-hour nudge
INSERT INTO T_VISIT(id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type, requested_at) VALUES
    (1, 1, 3, 1, 103, 20, 10, 'REQUESTED',  'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (2, 1, 4, 1, 104, 20, 10, 'CONFIRMED',  'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (3, 1, 5, 1, 105, 20, 10, 'CHECKED_IN', 'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (4, 1, 6, 1, 106, 20, 10, 'COMPLETED',  'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (5, 1, 7, 1, 107, 20, 10, 'EXPIRED',    'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (6, 1, 8, 1, 108, 20, 10, 'CANCELLED',  'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY)),
    (7, 1, 13, 2, 113, 21, 10, 'REQUESTED', 'ON_SITE', DATE_SUB(UTC_TIMESTAMP(), INTERVAL 2 DAY));

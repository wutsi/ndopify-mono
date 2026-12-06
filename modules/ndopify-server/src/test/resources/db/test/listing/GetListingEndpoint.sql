-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (2220957, NULL, 'CITY', 'CM', 'Douala', 'Douala'),
    (111, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos'),
    (222, 2370201, 'NEIGHBORHOOD', 'CM', 'Mvan', 'Mvan');

-- 100: customer (owner)   200: agent 20   900: other tenant
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (10, 1, 100),
    (90, 2, 900);

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201),
    (90, 2, 900, 2370201);

-- 1, 2, 3: mandates of agent 20   9: other tenant   6, 7: the two buildings   8: under offer
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, property_category, status, mandate_type, listing_type, city_id,
    price, price_periodicity_type, currency_code
) VALUES
    (1, 1, 10, 20, 'RESIDENTIAL', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 150000, 'MONTHLY', 'XAF'),
    (2, 1, 10, 20, 'RESIDENTIAL', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 300000, 'MONTHLY', 'XAF'),
    (3, 1, 10, 20, 'RESIDENTIAL', 'APPROVED', 'LISTING', 'SALE', 2220957, 80000000, 'NONE', 'XAF'),
    (9, 2, 90, 90, 'RESIDENTIAL', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 100000, 'MONTHLY', 'XAF'),
    (4, 1, 10, 20, 'RESIDENTIAL', 'CLOSED', 'LISTING', 'SALE', 2220957, 80000000, 'NONE', 'XAF'),
    (5, 1, 10, 20, 'RESIDENTIAL', 'CLOSED', 'LISTING', 'RENTAL', 2370201, 150000, 'MONTHLY', 'XAF'),
    (6, 1, 10, 20, 'COMMERCIAL', 'APPROVED', 'LISTING', 'RENTAL', 2370201, 900000, 'MONTHLY', 'XAF'),
    (7, 1, 10, 20, 'COMMERCIAL', 'APPROVED', 'LISTING', 'SALE', 2220957, 240000000, 'NONE', 'XAF'),
    (8, 1, 10, 20, 'RESIDENTIAL', 'UNDER_OFFER', 'LISTING', 'RENTAL', 2370201, 150000, 'MONTHLY', 'XAF');

-- 100: published apartment in Bastos   101: draft house in Mvan   102: published, for sale in Douala   900: other tenant
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    landmark, access_directions, longitude, latitude,
    property_type, furniture_type, rooms, bathrooms, living_rooms, kitchens, parkings, area, levels, floor_level,
    water_meter, dedicated_water_meter, water_tank, water_well,
    electricity_meter, dedicated_electricity_meter, generator_set, solar_panel,
    road_paved, track_accessible_by_car, track_inaccessible_by_car,
    secured_fenced, security_guard, video_surveillance,
    price, currency_code, price_periodicity_type, security_deposit, advance_rent, lease_term, notice_period,
    available_from, agent_remarks, title, summary, description,
    created_at, modified_at, published_at, ownership_verified
) VALUES
    (100, 1, 3, 1, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 111,
     'Near the embassy', 'Second street on the left', 11.5, 3.9,
     'APARTMENT', 'FULLY_FURNISHED', 2, 1, 1, 1, 1, 75, 1, 3,
     true, true, false, false,
     true, true, true, false,
     true, true, false,
     true, true, false,
     150000, 'XAF', 'MONTHLY', 2, 3, 12, 1,
     '2026-11-01', 'Keys at the guard', 'Nice apartment', 'Two rooms in Bastos', 'A long description',
     '2026-10-01 10:00:00', '2026-10-02 10:00:00', '2026-10-03 10:00:00', true),
    (101, 1, 0, 2, 20, 'RESIDENTIAL', 'RENTAL', 'DRAFT', 2370201, 222,
     null, null, null, null,
     'HOUSE', 'UNFURNISHED', 4, 2, 1, 1, 2, 200, 2, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     300000, 'XAF', 'MONTHLY', null, null, null, null,
     null, null, null, null, null,
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', null, false),
    (102, 1, 0, 3, 20, 'RESIDENTIAL', 'SALE', 'PUBLISHED', 2220957, null,
     null, null, null, null,
     'APARTMENT', null, 3, 1, 1, 1, null, 120, null, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     80000000, 'XAF', 'NONE', null, null, null, null,
     '2027-03-01', null, null, null, null,
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00', false),
    (900, 2, 0, 9, 90, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 111,
     null, null, null, null,
     'APARTMENT', null, 2, 1, 1, 1, null, 70, null, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     100000, 'XAF', 'MONTHLY', null, null, null, null,
     null, null, null, null, null,
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00', false),
    (103, 1, 0, 4, 20, 'RESIDENTIAL', 'SALE', 'SOLD', 2220957, null,
     null, null, null, null,
     'APARTMENT', null, 3, 1, 1, 1, null, 120, null, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     80000000, 'XAF', 'NONE', null, null, null, null,
     '2027-03-01', null, null, null, null,
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00', false),
    (104, 1, 0, 5, 20, 'RESIDENTIAL', 'RENTAL', 'RENTED', 2370201, 111,
     null, null, null, null,
     'APARTMENT', null, 2, 1, 1, 1, null, 70, null, null,
     false, false, false, false,
     false, false, false, false,
     false, false, false,
     false, false, false,
     150000, 'XAF', 'MONTHLY', null, null, null, null,
     null, null, null, null, null,
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00', false);

-- 100: location and terms verified, 5 photos (none rejected), so photos verified too   101: 5 photos, one rejected
INSERT INTO T_LISTING_SECTION(id, tenant_id, listing_id, section, verified_at) VALUES
    (1000, 1, 100, 'LOCATION', '2026-10-02 10:00:00'),
    (1001, 1, 100, 'TERMS', '2026-10-02 11:00:00');

-- 105: a building sold as a whole   106: a rented building, with today's checklist
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, area, levels, units,
    price, currency_code, price_periodicity_type,
    created_at, modified_at, published_at
) VALUES
    (105, 1, 0, 7, 20, 'COMMERCIAL', 'SALE', 'PUBLISHED', 2220957, NULL,
     'BUILDING', 850, 3, 12,
     240000000, 'XAF', 'NONE',
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00'),
    (106, 1, 0, 6, 20, 'COMMERCIAL', 'RENTAL', 'PUBLISHED', 2370201, 111,
     'BUILDING', 850, 3, 12,
     900000, 'XAF', 'MONTHLY',
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00');

-- 107: a published rental whose mandate is under offer
INSERT INTO T_LISTING(
    id, tenant_id, version, mandate_id, agent_id, property_category, listing_type, status, city_id, neighborhood_id,
    property_type, area, levels, units,
    price, currency_code, price_periodicity_type,
    created_at, modified_at, published_at
) VALUES
    (107, 1, 0, 8, 20, 'RESIDENTIAL', 'RENTAL', 'PUBLISHED', 2370201, 111,
     'APARTMENT', 75, 1, NULL,
     150000, 'XAF', 'MONTHLY',
     '2026-10-01 10:00:00', '2026-10-01 10:00:00', '2026-10-01 10:00:00');

INSERT INTO T_LISTING_IMAGE(id, tenant_id, listing_id, path, url, status) VALUES
    (1000, 1, 100, 'listings/100/images/1.png', 'https://localhost/listings/100/images/1.png', 'VERIFIED'),
    (1001, 1, 100, 'listings/100/images/2.png', 'https://localhost/listings/100/images/2.png', 'VERIFIED'),
    (1002, 1, 100, 'listings/100/images/3.png', 'https://localhost/listings/100/images/3.png', 'PENDING_VERIFICATION'),
    (1003, 1, 100, 'listings/100/images/4.png', 'https://localhost/listings/100/images/4.png', 'PENDING_VERIFICATION'),
    (1004, 1, 100, 'listings/100/images/5.png', 'https://localhost/listings/100/images/5.png', 'VERIFIED'),
    (1010, 1, 101, 'listings/101/images/1.png', 'https://localhost/listings/101/images/1.png', 'VERIFIED'),
    (1011, 1, 101, 'listings/101/images/2.png', 'https://localhost/listings/101/images/2.png', 'VERIFIED'),
    (1012, 1, 101, 'listings/101/images/3.png', 'https://localhost/listings/101/images/3.png', 'REJECTED'),
    (1013, 1, 101, 'listings/101/images/4.png', 'https://localhost/listings/101/images/4.png', 'VERIFIED'),
    (1014, 1, 101, 'listings/101/images/5.png', 'https://localhost/listings/101/images/5.png', 'VERIFIED'),
    (1030, 1, 103, 'listings/103/images/1.png', 'https://localhost/listings/103/images/1.png', 'VERIFIED'),
    (1031, 1, 103, 'listings/103/images/2.png', 'https://localhost/listings/103/images/2.png', 'PENDING_VERIFICATION');

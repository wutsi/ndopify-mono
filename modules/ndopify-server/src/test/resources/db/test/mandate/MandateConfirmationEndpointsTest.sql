-- Tenant 1 hosts the public wizards and their confirmation page; tenant 2 proves the link's tenant isolation.
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, partner_central_url, public_portal_url) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com', 'https://ndopify-web-test-97e7bcf0539c.herokuapp.com'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM', 'https://partner.other.test', 'https://web.other.test');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde'),
    (111, 2370201, 'NEIGHBORHOOD', 'CM', 'Bastos', 'Bastos');

-- User 11 is the caller of AuthorizationAwareEndpointIntegrationTest: its party owns ray.sponsible@gmail.com.
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible', 'VERIFIED'),
    (200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible', 'VERIFIED');

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (11, 'ray.sponsible@gmail.com', false, '2026-10-01 10:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (11, 1, 11, 100, false);

-- A verified agent in the request's city, so a confirmed mandate is offered exactly as today.
INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (20, 1, 200, 2370201);

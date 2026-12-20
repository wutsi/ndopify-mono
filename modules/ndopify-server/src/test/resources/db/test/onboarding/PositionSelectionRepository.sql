-- Two tenants, their verified agents, an owner/customer, a mandate and a DRAFT listing for the selection foreign keys
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_LOCATION(id, parent_fk, type, country, name, ascii_name) VALUES
    (2370201, NULL, 'CITY', 'CM', 'Yaounde', 'Yaounde');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status, created_at, modified_at) VALUES
    (200, 1, 'agent.one@example.test', 'Agent', 'One', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (300, 1, 'owner.one@example.test', 'Owner', 'One', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (900, 2, 'agent.other@example.test', 'Agent', 'Other', 'VERIFIED', '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (930, 2, 'owner.two@example.test', 'Owner', 'Two', 'PENDING_VERIFICATION', '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_AGENT(id, tenant_id, party_id, city_id, created_at, modified_at) VALUES
    (20, 1, 200, 2370201, '2024-06-10 00:00:00', '2024-06-10 00:00:00'),
    (90, 2, 900, 2370201, '2024-06-10 00:00:00', '2024-06-10 00:00:00');

INSERT INTO T_CUSTOMER(id, tenant_id, party_id) VALUES
    (30, 1, 300),
    (930, 2, 930);

INSERT INTO T_MANDATE(id, tenant_id, customer_id, agent_id, city_id, status, listing_type) VALUES
    (200, 1, 30, 20, 2370201, 'ACTIVE', 'RENTAL'),
    (900, 2, 930, 90, 2370201, 'ACTIVE', 'RENTAL');

INSERT INTO T_LISTING(id, tenant_id, mandate_id, agent_id, status, city_id) VALUES
    (100, 1, 200, 20, 'DRAFT', 2370201),
    (900, 2, 900, 90, 'DRAFT', 2370201);

INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible'),
    (101, 1, 'john.smith@gmail.com', 'John', 'Smith'),
    (900, 2, 'other.tenant@example.com', 'Other', 'Tenant');

INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, content_url, content_hash, signed_content_url, signed_content_hash, duration_months, signature_requested_at, signature_deadline, valid_from, valid_until, created_at, signed_at, commission_rate, commission_rate_percent) VALUES
    ('c-1', 1, 'MNDT-2024-000001', 'SEARCH', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/contracts/c-1.pdf', '1111111111111111111111111111111111111111111111111111111111111111', 'https://cdn.ndopify.com/contracts/MNDT-2024-000001.pdf', '4444444444444444444444444444444444444444444444444444444444444444', 6, '2099-05-25 00:00:00', '2099-06-01 00:00:00', null, null, '2024-05-20 00:00:00', null, null, null),
    ('c-9', 2, 'MNDT-2024-000001', 'SEARCH', 'PENDING_SIGNATURE', 'https://cdn.ndopify.com/contracts/c-9.pdf', null, null, null, 6, null, '2099-06-01 00:00:00', null, null, '2024-05-20 00:00:00', null, null, null);

-- A sale contract: its commission is stored in % of the sale price, with auto-renewal on
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, created_at, commission_rate, commission_rate_percent) VALUES
    ('c-2', 1, 'MNDT-2024-000002', 'SALE_SEARCH', 'PENDING_SIGNATURE', 6, true, '2024-05-20 00:00:00', 7, null);

-- c-5: written by the previous release, legacy commission_rate only; c-6: a rental with the new column; c-3: a rental with neither
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, created_at, commission_rate, commission_rate_percent) VALUES
    ('c-5', 1, 'MNDT-2024-000005', 'SEARCH', 'PENDING_SIGNATURE', 6, '2024-05-20 00:00:00', 7, null),
    ('c-6', 1, 'MNDT-2024-000006', 'SEARCH', 'PENDING_SIGNATURE', 6, '2024-05-20 00:00:00', null, 8.33),
    ('c-3', 1, 'MNDT-2024-000003', 'SEARCH', 'PENDING_SIGNATURE', 6, '2024-05-20 00:00:00', null, null);

-- #890: c-7 renewed twice (auto-renewal on); c-8 cancelled
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, auto_renewal, valid_from, valid_until, created_at, signed_at) VALUES
    ('c-7', 1, 'MNDT-2024-000007', 'SEARCH', 'SIGNED', 6, true, '2025-11-29 00:00:00', '2027-05-29 00:00:00', '2025-11-29 00:00:00', '2025-11-29 00:00:00'),
    ('c-8', 1, 'MNDT-2024-000008', 'SEARCH', 'CANCELLED', 6, true, '2025-11-29 00:00:00', '2026-05-29 00:00:00', '2025-11-29 00:00:00', '2025-11-29 00:00:00');

INSERT INTO T_CONTRACT_RENEWAL(id, tenant_id, contract_id, renewed_at, valid_until) VALUES
    ('cr-2', 1, 'c-7', '2026-11-29 00:00:00', '2027-05-29 00:00:00'),
    ('cr-1', 1, 'c-7', '2026-05-29 00:00:00', '2026-11-29 00:00:00');

INSERT INTO T_CONTRACT_PARTY(id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signed, ip_address, user_agent, signed_at, signature_salt, signature_hash) VALUES
    ('cp-1', 1, 'c-1', 100, 'MANDATOR', 'Ray Sponsible', 'ray.sponsible@gmail.com', true, '10.0.0.1', 'Mozilla/5.0', '2024-05-21 00:00:00', '55555555555555555555555555555555', '2222222222222222222222222222222222222222222222222222222222222222'),
    ('cp-2', 1, 'c-1', 101, 'GUARANTOR', 'John Smith', 'john.smith@gmail.com', false, null, null, null, null, null),
    ('cp-9', 2, 'c-9', 900, 'MANDATOR', 'Other Tenant', 'other.tenant@example.com', false, null, null, null, null, null);

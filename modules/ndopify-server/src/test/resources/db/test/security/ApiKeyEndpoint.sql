INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM'),
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

-- application 2 is admin-console (V1_3); the table's rows survive clean.sql
INSERT INTO T_ROLE(id, application_id, code) VALUES
    (1, 2, 'admin'),
    (2, 2, 'support');

INSERT INTO T_USER(id, email, deleted) VALUES
    (11, 'admin@example.com', false),
    (12, 'other-admin@example.com', false),
    (13, 'tenant-2@example.com', false),
    (14, 'support@example.com', false),
    (15, 'no-member@example.com', false),
    (16, 'no-key@example.com', false);

-- user 15 has no membership on purpose: its key is refused USER_INVALID
INSERT INTO T_MEMBERSHIP(id, tenant_id, user_id) VALUES
    (11, 1, 11),
    (12, 1, 12),
    (13, 2, 13),
    (14, 1, 14),
    (16, 1, 16);

INSERT INTO T_USER_APPLICATION(id, membership_id, application_id) VALUES
    (11, 11, 2),
    (12, 12, 2),
    (13, 13, 2),
    (14, 14, 2),
    (16, 16, 2);

INSERT INTO T_USER_APPLICATION_ROLE(user_application_id, role_id) VALUES
    (11, 1), (12, 1), (13, 1), (14, 2), (16, 1);

-- secret_hash = SHA-256 of the 43-character secret used by the tests:
-- A, E (expired), R (revoked), S (support), N (no member), T (tenant 2), B and C unused placeholders
INSERT INTO T_API_KEY(id, tenant_id, user_id, label, secret_hash, scope, expires_at, revoked_at, created_at) VALUES
    (1, 1, 11, 'laptop',
     '0f007385b6f9d4b7eeb2748605afe1a984a0a3bfa3f014d09e2a784ce9e5cd1a', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (2, 1, 12, 'other',
     '412dc46cc9e3cb26f29f7c1415c556349af62904c5d15b0a2d8cfdc5cfa22b34', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (3, 2, 13, 'tenant-2-other',
     '942014af03195c97fc8a6121a03e1660b89027a538325a101eba426dacd7e587', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (4, 1, 11, 'expired',
     '59ae66da6ed3bbc4459e26cbdb0cfff96cfb74742b386dae8bdd429dfe7b1f9c', 'read-only', '2020-01-01 00:00:00', NULL, NOW()),
    (5, 1, 11, 'revoked',
     'aa8ffb1c590548b4ee05be9bf4f948bee140dab61a6c53c11503591cfbb057ff', 'read-only', '2099-01-01 00:00:00', '2026-01-01 00:00:00', NOW()),
    (6, 1, 14, 'support',
     'b0679324228c35931acdfa8a487f94873c05094138a477994a5bdba6d6c24a56', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (7, 1, 15, 'no-member',
     'bea2ecf4bb508303b9abdaceab179dec7ce1d39901320a812855aea1bf46aebf', 'read-only', '2099-01-01 00:00:00', NULL, NOW()),
    (8, 2, 13, 'tenant-2',
     '8a652abf7512959a7ecf7abe32a2bb4634c0b03fc93008b0365ed67933bff00c', 'read-only', '2099-01-01 00:00:00', NULL, NOW());

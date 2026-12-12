INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code, number_format, currency_code, currency_symbol, monetary_format, date_format, time_format, date_time_format, logo_url)
VALUES
    (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', '#,###,##0.00', 'XAF', 'FCFA', '#,###,##0 FCFA', 'yyyy-MM-dd', 'HH:mm', 'yyyy-MM-dd HH:mm', 'https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/logo.png');

-- Tenants referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (2, 'Other', 'other.localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_ROLE(id, application_id, code) VALUES
  (31, 3, 'AGENT');


-- 1: valid OTP ("123456")        2: expired OTP            3: password only, never asked for an OTP
-- 4: valid OTP, no access to app 5: no factor yet (full flow)
-- 6: expired OTP, issued after a previous login and never used
-- 7: valid OTP, member of tenant 2 only
-- 8: valid OTP, access to e-signature (a signer) only
-- 9: valid OTP, account locked until 2099       10: valid OTP, lock expired in 2020
INSERT INTO T_USER (id, email, deleted, created_at, deleted_at) VALUES
  (1, 'ray.sponsible@gmail.com', false, NOW(), NULL),
  (2, 'expired-otp@gmail.com', false, NOW(), NULL),
  (3, 'no-otp@gmail.com', false, NOW(), NULL),
  (4, 'no-access@gmail.com', false, NOW(), NULL),
  (5, 'flow@gmail.com', false, NOW(), NULL),
  (6, 'expired-after-login@gmail.com', false, NOW(), NULL),
  (7, 'other-tenant@gmail.com', false, NOW(), NULL),
  (8, 'signer@gmail.com', false, NOW(), NULL),
  (9, 'locked-otp@gmail.com', false, NOW(), NULL),
  (10, 'expired-lock-otp@gmail.com', false, NOW(), NULL),
  (11, 'counted-otp@gmail.com', false, NOW(), NULL);

-- 1's membership has a party (its id goes in the token), the others none
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id) VALUES
  (1, 1, 1, 100);

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id) VALUES
  (2, 1, 2),
  (3, 1, 3),
  (4, 1, 4),
  (5, 1, 5),
  (6, 1, 6),
  (7, 2, 7),
  (8, 1, 8),
  (9, 1, 9),
  (10, 1, 10),
  (11, 1, 11);

-- data = md5("<code>-<salt>"), same as PasswordEncryptor.
INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at, last_logged_in_at) VALUES
  (1, 1, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL),
  (2, 2, 'OTP', '123456-test-salt', 'test-salt', '2019-01-01 00:00:00', '2019-01-01 00:00:00', '2020-01-01 00:00:00', NULL),
  (3, 3, 'PASSWORD', 'secret-password', NULL, NOW(), NOW(), NULL, NULL),
  (4, 4, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL),
  (6, 6, 'OTP', '123456-test-salt', 'test-salt', '2019-06-01 00:00:00', '2019-06-01 00:00:00', '2020-01-01 00:00:00', '2019-01-01 00:00:00'),
  (7, 7, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL),
  (8, 8, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL);

-- 9: locked for good (from this run's point of view), 5 wrong codes already counted
-- 10: the same 5 wrong codes, but the lock ended in 2020
-- 11: two wrong codes already counted, not locked
INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at, last_logged_in_at, failed_attempts, locked_until) VALUES
  (9, 9, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL, 5, '2099-01-01 00:00:00'),
  (10, 10, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL, 5, '2020-01-01 00:00:00'),
  (11, 11, 'OTP', '123456-test-salt', 'test-salt', NOW(), NOW(), '2099-01-01 00:00:00', NULL, 2, NULL);

INSERT INTO T_USER_APPLICATION (id, membership_id, application_id) VALUES
  (11, 1, 3),
  (21, 2, 3),
  (31, 3, 3),
  (51, 5, 3),
  (61, 6, 3),
  (71, 7, 3),
  (81, 8, 4),
  (91, 9, 3),
  (101, 10, 3),
  (111, 11, 3);

INSERT INTO T_USER_APPLICATION_ROLE (user_application_id, role_id) VALUES
  (11, 31),
  (51, 31),
  (71, 31);

INSERT INTO T_TENANT(id, active, name, domain_name, locales, country_code, number_format, currency_code, currency_symbol, monetary_format, date_format, time_format, date_time_format, logo_url)
VALUES
    (1, true, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', '#,###,##0.00', 'XAF', 'FCFA', '#,###,##0 FCFA', 'yyyy-MM-dd', 'HH:mm', 'yyyy-MM-dd HH:mm', 'https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/logo.png'),
    (2, true, 'Autre Marque', 'other.localhost', 'fr-CM', 'CM', '#,###,##0.00', 'XAF', 'FCFA', '#,###,##0 FCFA', 'yyyy-MM-dd', 'HH:mm', 'yyyy-MM-dd HH:mm', 'https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/other-logo.png');

INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, created_at, modified_at) VALUES
  (100, 1, 'ray.sponsible@gmail.com', 'Ray', 'Sponsible', NOW(), NOW());

-- user 1: has a party (display name)
-- user 2: already has an OTP and a password, member of tenants 1 and 2
-- user 3: member of tenant 2 only
-- user 9: OTP account locked until 2099      user 10: OTP account whose lock ended in 2020
-- user 4: two wrong codes already counted, not locked
INSERT INTO T_USER (id, email, deleted, created_at, deleted_at) VALUES
  (1, 'ray.sponsible@gmail.com', false, NOW(), NULL),
  (2, 'has-otp@gmail.com', false, NOW(), NULL),
  (3, 'other-tenant@gmail.com', false, NOW(), NULL),
  (4, 'counted-otp@gmail.com', false, NOW(), NULL),
  (9, 'locked-otp@gmail.com', false, NOW(), NULL),
  (10, 'expired-lock-otp@gmail.com', false, NOW(), NULL);

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id) VALUES
  (1, 1, 1, 100),
  (2, 1, 2, NULL),
  (3, 2, 3, NULL),
  (4, 2, 2, NULL),
  (11, 1, 4, NULL),
  (9, 1, 9, NULL),
  (10, 1, 10, NULL);

INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at) VALUES
  (21, 2, 'PASSWORD', 'secret-password', NULL, '2019-01-01 00:00:00', '2019-01-01 00:00:00', NULL),
  (22, 2, 'OTP', 'old-otp-hash', 'old-salt', '2019-01-01 00:00:00', '2019-01-01 00:00:00', '2020-01-01 00:00:00');

INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at, failed_attempts, locked_until) VALUES
  (23, 4, 'OTP', 'old-otp-hash', 'old-salt', NOW(), NOW(), '2020-01-01 00:00:00', 2, NULL),
  (9, 9, 'OTP', 'old-hash', 'old-salt', NOW(), NOW(), '2099-01-01 00:00:00', 5, '2099-01-01 00:00:00'),
  (10, 10, 'OTP', 'old-hash', 'old-salt', NOW(), NOW(), '2099-01-01 00:00:00', 5, '2020-01-01 00:00:00');

-- user 1: access to partner-central, so that a code received here can sign in
INSERT INTO T_USER_APPLICATION (id, membership_id, application_id) VALUES
  (11, 1, 3);

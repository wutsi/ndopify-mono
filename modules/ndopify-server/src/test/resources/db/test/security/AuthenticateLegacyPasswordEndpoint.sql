-- Tenant referenced by the tenant-scoped rows below
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_USER (id, email, deleted, created_at, deleted_at) VALUES
  (1, 'legacy-password@gmail.com', false, NOW(), NULL);

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id) VALUES
  (1, 1, 1);

-- A password row written before #359: data = md5("secret-legacy-salt"), with its salt
INSERT INTO T_AUTH_FACTOR (id, user_id, auth_type, data, salt, created_at, modified_at, expires_at) VALUES
  (1, 1, 'PASSWORD', '4c614b403b2a9aff9e5b91067002c828', 'legacy-salt', NOW(), NOW(), NULL);

INSERT INTO T_USER_APPLICATION (id, membership_id, application_id) VALUES
  (11, 1, 1);

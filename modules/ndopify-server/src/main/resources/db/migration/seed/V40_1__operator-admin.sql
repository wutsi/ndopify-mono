-- #623: the operator's bootstrap admin in LOCAL and TEST only. This location is loaded by application.yml (LOCAL) and
-- application-test.yml (TEST), never by application-prod.yml. The password is the TEST-only `admin`; rotate it in
-- TEST once the operator's key exists. Every insert is a no-op when the row exists, so a rotated password survives.
INSERT INTO T_USER (email)
SELECT 'admin@ndopify.com'
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'admin@ndopify.com');

INSERT INTO T_MEMBERSHIP (tenant_id, user_id)
SELECT 1, u.id
FROM T_USER u
WHERE u.email = 'admin@ndopify.com'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_AUTH_FACTOR (user_id, auth_type, data)
SELECT u.id, 'PASSWORD', '$2a$10$iXHhR6st8AI21vXU4trWae9Tdupuw6i9ni1H9UhHyXTzqiPIYW4uq'
FROM T_USER u
WHERE u.email = 'admin@ndopify.com'
  AND NOT EXISTS (SELECT 1 FROM T_AUTH_FACTOR f WHERE f.user_id = u.id AND f.auth_type = 'PASSWORD');

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'admin-console'
WHERE u.email = 'admin@ndopify.com' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id);

INSERT INTO T_USER_APPLICATION_ROLE (user_application_id, role_id)
SELECT ua.id, r.id
FROM T_USER_APPLICATION ua
JOIN T_MEMBERSHIP m ON m.id = ua.membership_id
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.id = ua.application_id
JOIN T_ROLE r ON r.application_id = a.id AND r.code = 'admin'
WHERE u.email = 'admin@ndopify.com' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION_ROLE x WHERE x.user_application_id = ua.id AND x.role_id = r.id);

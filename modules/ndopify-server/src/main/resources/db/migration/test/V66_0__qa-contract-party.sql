-- PRD-010 / #953: the `contract-party` QA persona: the Customer who signs. TEST only (this location is loaded by
-- application-test.yml only, never by LOCAL or PROD). Its address already counts as confirmed, so a Mandate it submits
-- is dispatched without an e-mail. Every insert is a no-op when the row exists, so applying the script twice keeps one
-- account. The address comes from the Flyway placeholder `${qaEmailDomain}`, the QA_EMAIL_DOMAIN the QA sign-in reads
-- at runtime.
--
-- Invented data only: no identity document, KYC case, payment method or Agent row; E-signature access without any role.

INSERT INTO T_USER (email)
SELECT 'contract-party@${qaEmailDomain}'
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'contract-party@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Marc', 'Locataire (fictif)', 'contract-party@${qaEmailDomain}', 'PENDING_VERIFICATION'
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'contract-party@${qaEmailDomain}');

INSERT INTO T_CUSTOMER (tenant_id, party_id, whatsapp_number)
SELECT 1, p.id, '+237699000004'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'contract-party@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_CUSTOMER c WHERE c.party_id = p.id);

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'contract-party@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'e-signature'
WHERE u.email = 'contract-party@${qaEmailDomain}' AND m.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id);

INSERT INTO T_CONFIRMED_EMAIL (email_hash, confirmed_at)
SELECT SHA2(LOWER(TRIM('contract-party@${qaEmailDomain}')), 256), NOW()
WHERE NOT EXISTS (
  SELECT 1 FROM T_CONFIRMED_EMAIL WHERE email_hash = SHA2(LOWER(TRIM('contract-party@${qaEmailDomain}')), 256)
);

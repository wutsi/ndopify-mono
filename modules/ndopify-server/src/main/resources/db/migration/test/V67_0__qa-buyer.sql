-- PRD-010 §7 / #971: the `buyer` QA persona: the second Customer, the Buyer and Renter of the checks' deals. TEST
-- only (loaded by application-test.yml, never LOCAL or PROD). Its address already counts as confirmed, so the
-- search mandate it submits is dispatched without an e-mail. Every insert is a no-op when the row exists.
-- Invented data only: no identity document, KYC case, payment method or Agent row; E-signature access without role.

INSERT INTO T_USER (email)
SELECT 'buyer@${qaEmailDomain}'
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'buyer@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Awa', 'Acheteur (fictif)', 'buyer@${qaEmailDomain}', 'PENDING_VERIFICATION'
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'buyer@${qaEmailDomain}');

INSERT INTO T_CUSTOMER (tenant_id, party_id, whatsapp_number)
SELECT 1, p.id, '+237699000005'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'buyer@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_CUSTOMER c WHERE c.party_id = p.id);

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'buyer@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.id = a.id AND a.code = 'e-signature'
WHERE u.email = 'buyer@${qaEmailDomain}' AND m.tenant_id = 1
  AND NOT EXISTS (
      SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
  );

INSERT INTO T_CONFIRMED_EMAIL (email_hash, confirmed_at)
SELECT SHA2(LOWER(TRIM('buyer@${qaEmailDomain}')), 256), NOW()
WHERE NOT EXISTS (
  SELECT 1 FROM T_CONFIRMED_EMAIL WHERE email_hash = SHA2(LOWER(TRIM('buyer@${qaEmailDomain}')), 256)
);

-- PRD-010 §7 / #973: the second-agent QA persona: a second verified Agent of Ville Test Occupée for two-Agent deals.
-- TEST only (loaded by application-test.yml, never LOCAL or PROD). Its address uses the owner-supplied domain from the
-- Flyway placeholder `${qaEmailDomain}`, as the other QA personas do. Invented data only: no identity document, KYC
-- image, payment method, Customer or role; Partner Central access without role. Every insert is a no-op when the row
-- exists, keyed on its natural key.

INSERT INTO T_USER (email)
SELECT 'second-agent@${qaEmailDomain}' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'second-agent@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Claire', 'Partagée (fictif)', 'second-agent@${qaEmailDomain}', 'VERIFIED' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'second-agent@${qaEmailDomain}'
);

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'partner-central'
WHERE m.tenant_id = 1 AND u.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
  );

INSERT INTO T_AGENT (tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at)
SELECT 1, p.id, '+237699000006', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW()
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT a WHERE a.party_id = p.id);

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520011
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520011
  );

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520012
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520012
  );

INSERT INTO T_KYC_CASE (id, tenant_id, party_id, status)
SELECT 'qa-kyc-second-agent', 1, p.id, 'VERIFIED'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_KYC_CASE c WHERE c.id = 'qa-kyc-second-agent');

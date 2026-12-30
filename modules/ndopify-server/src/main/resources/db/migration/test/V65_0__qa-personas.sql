-- PRD-010 / #952: the three QA persona Agents and their reserved cities, on TEST only (this location is loaded by
-- application-test.yml, never by LOCAL or PROD). The persona addresses use the owner-supplied domain from the Flyway
-- placeholder `${qaEmailDomain}`, which matches the runtime `ndopify.qa.sign-in.email-domain`. Every insert is a no-op
-- when its row exists, keyed on its natural key, so applying it twice keeps one account per persona.
--
-- Invented data only: no identity document, image or payment method, and Partner Central access without any role.

INSERT INTO T_LOCATION (id, parent_fk, name, ascii_name, type, country)
SELECT 9520001, NULL, 'Ville Test Occupée', 'Ville-Test-Occupee', 'CITY', 'CM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520001);

INSERT INTO T_LOCATION (id, parent_fk, name, ascii_name, type, country)
SELECT 9520002, NULL, 'Ville Test Nouvelle', 'Ville-Test-Nouvelle', 'CITY', 'CM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520002);

INSERT INTO T_LOCATION (id, parent_fk, name, ascii_name, type, country)
SELECT 9520011, 9520001, 'Quartier Test Occupé 1', 'Quartier-Test-Occupe-1', 'NEIGHBORHOOD', 'CM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520011);

INSERT INTO T_LOCATION (id, parent_fk, name, ascii_name, type, country)
SELECT 9520012, 9520001, 'Quartier Test Occupé 2', 'Quartier-Test-Occupe-2', 'NEIGHBORHOOD', 'CM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520012);

INSERT INTO T_LOCATION (id, parent_fk, name, ascii_name, type, country)
SELECT 9520021, 9520002, 'Quartier Test Nouveau', 'Quartier-Test-Nouveau', 'NEIGHBORHOOD', 'CM' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_LOCATION WHERE id = 9520021);

-- busy-agent: Brigitte Occupée (fictif), a verified Agent of Ville Test Occupée
INSERT INTO T_USER (email)
SELECT 'busy-agent@${qaEmailDomain}' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'busy-agent@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Brigitte', 'Occupée (fictif)', 'busy-agent@${qaEmailDomain}', 'VERIFIED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'busy-agent@${qaEmailDomain}');

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'partner-central'
WHERE m.tenant_id = 1 AND u.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
  );

INSERT INTO T_AGENT (tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at)
SELECT 1, p.id, '+237699000003', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW()
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT a WHERE a.party_id = p.id);

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520011
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520011);

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520012
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520012);

INSERT INTO T_KYC_CASE (id, tenant_id, party_id, status)
SELECT 'qa-kyc-busy-agent', 1, p.id, 'VERIFIED'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'busy-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_KYC_CASE c WHERE c.id = 'qa-kyc-busy-agent');

-- new-agent: Nadine Nouvelle (fictif), a verified Agent who owns nothing, of Ville Test Nouvelle
INSERT INTO T_USER (email)
SELECT 'new-agent@${qaEmailDomain}' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'new-agent@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Nadine', 'Nouvelle (fictif)', 'new-agent@${qaEmailDomain}', 'VERIFIED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'new-agent@${qaEmailDomain}');

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'new-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'partner-central'
WHERE m.tenant_id = 1 AND u.email = 'new-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
  );

INSERT INTO T_AGENT (tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at)
SELECT 1, p.id, '+237699000001', 'INDEPENDANT', 'NOVICE', 9520002, NOW()
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'new-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT a WHERE a.party_id = p.id);

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520021
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'new-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520021);

INSERT INTO T_KYC_CASE (id, tenant_id, party_id, status)
SELECT 'qa-kyc-new-agent', 1, p.id, 'VERIFIED'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'new-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_KYC_CASE c WHERE c.id = 'qa-kyc-new-agent');

-- rejected-agent: Rémi Refusé (fictif), whose KYC is rejected, of Ville Test Occupée
INSERT INTO T_USER (email)
SELECT 'rejected-agent@${qaEmailDomain}' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'rejected-agent@${qaEmailDomain}');

INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
SELECT 1, 'Rémi', 'Refusé (fictif)', 'rejected-agent@${qaEmailDomain}', 'REJECTED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'rejected-agent@${qaEmailDomain}');

INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
SELECT 1, u.id, p.id
FROM T_USER u
JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
WHERE u.email = 'rejected-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

INSERT INTO T_USER_APPLICATION (membership_id, application_id)
SELECT m.id, a.id
FROM T_MEMBERSHIP m
JOIN T_USER u ON u.id = m.user_id
JOIN T_APPLICATION a ON a.code = 'partner-central'
WHERE m.tenant_id = 1 AND u.email = 'rejected-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
  );

INSERT INTO T_AGENT (tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id)
SELECT 1, p.id, '+237699000002', 'INDEPENDANT', 'NOVICE', 9520001
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'rejected-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_AGENT a WHERE a.party_id = p.id);

INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
SELECT a.id, 9520011
FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
WHERE p.tenant_id = 1 AND p.email = 'rejected-agent@${qaEmailDomain}'
  AND NOT EXISTS (
      SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520011
  );

INSERT INTO T_KYC_CASE (id, tenant_id, party_id, status, error_code)
SELECT 'qa-kyc-rejected-agent', 1, p.id, 'REJECTED', 'IDENTIFICATION_REJECTED'
FROM T_PARTY p
WHERE p.tenant_id = 1 AND p.email = 'rejected-agent@${qaEmailDomain}'
  AND NOT EXISTS (SELECT 1 FROM T_KYC_CASE c WHERE c.id = 'qa-kyc-rejected-agent');

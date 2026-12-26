-- On top of OfferEndpoint.sql + HandoffOfferEndpoint.sql: the offers the Agent's resend endpoint e-mails or refuses
-- (#920). A is the search agent (user 11, agent 20), B the listing's agent (user 12, agent 30), the buyer customer 10
-- and the owner customer 12; dates are relative to UTC_TIMESTAMP(), the datasource's UTC clock.
-- 6101: awaiting the buyer, never e-mailed, deadline in 4 days (A resends: anchored to 7 days)
-- 6102: awaiting the buyer, attempted a minute ago (refused rate-limited; allowed once 16 minutes ago)
-- 6103: awaiting the buyer, buyer e-mail already left, deadline in 6 days (A resends again, deadline unchanged)
-- 6104: awaiting the buyer past its deadline (refused expired)
-- 6105: with the owner, owner's e-mail never attempted, owner's deadline in 5 days, buyer attempted a minute ago
--       (B resends: anchored to 7 days; the buyer's recent attempt does not throttle the owner)
-- 6106: with the owner past the owner's deadline (refused expired)
-- 6107: with the listing's agent (refused: awaits no answer)
-- 6108: with the owner, owner attempted a minute ago (refused rate-limited; allowed once 16 minutes ago)

-- 13: another agent of tenant 1 (party 301), to refuse an outsider's resend
INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name) VALUES
    (301, 1, 'other.agent@example.com', 'Other', 'Agent');
INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (13, 'other.agent@example.com', false, '2024-06-10 00:00:00');
INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (13, 1, 13, 301, false);
INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES
    (31, 1, 301, 2370201);

INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, link_id, sent_at, deadline,
    forwarded_at, transmitted_at, owner_deadline,
    buyer_email_sent_at, buyer_email_attempt_at, owner_email_sent_at, owner_email_attempt_at,
    version, created_at, modified_at
) VALUES
    (6101, 1, 1, 20, 120, 'OFF-2026-000301', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006101', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 4 DAY, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6102, 1, 1, 20, 120, 'OFF-2026-000302', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006102', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 1 MINUTE, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6103, 1, 1, 20, 120, 'OFF-2026-000303', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006103', UTC_TIMESTAMP() - INTERVAL 1 DAY,
     UTC_TIMESTAMP() + INTERVAL 6 DAY, NULL, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 1 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 DAY, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6104, 1, 1, 20, 120, 'OFF-2026-000304', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006104', UTC_TIMESTAMP() - INTERVAL 8 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 HOUR, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6105, 1, 1, 20, 120, 'OFF-2026-000305', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006105', UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, UTC_TIMESTAMP() - INTERVAL 1 HOUR, UTC_TIMESTAMP() - INTERVAL 1 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, UTC_TIMESTAMP() - INTERVAL 1 MINUTE, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6106, 1, 1, 20, 120, 'OFF-2026-000306', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006106', UTC_TIMESTAMP() - INTERVAL 8 DAY,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY, UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 HOUR, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6107, 1, 1, 20, 120, 'OFF-2026-000307', 'WITH_AGENT', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006107', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, UTC_TIMESTAMP() - INTERVAL 1 HOUR, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6108, 1, 1, 20, 120, 'OFF-2026-000308', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006108', UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, UTC_TIMESTAMP() - INTERVAL 1 HOUR, UTC_TIMESTAMP() - INTERVAL 1 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 1 MINUTE, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

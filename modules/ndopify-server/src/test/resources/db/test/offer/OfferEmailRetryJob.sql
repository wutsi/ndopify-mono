-- On top of OfferEndpoint.sql + HandoffOfferEndpoint.sql: offers whose e-mails may be retried (#920).
-- 6201: awaiting the buyer, never e-mailed (sent)
-- 6202: awaiting the buyer, attempted a minute ago (waits for the retry interval)
-- 6203: awaiting the buyer, buyer e-mail already recorded (left alone)
-- 6204: awaiting the buyer past its deadline (left to expire)
-- 6205: with the owner, never e-mailed (sent)
-- 6206: with the owner, owner e-mail already recorded (left alone)
-- 6207: tenant 2's awaiting buyer, never e-mailed (sent by tenant 2's run)

INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, link_id, sent_at, deadline, forwarded_at, transmitted_at,
    owner_deadline, buyer_email_sent_at, buyer_email_attempt_at, owner_email_sent_at, owner_email_attempt_at,
    version, created_at, modified_at
) VALUES
    (6201, 1, 1, 20, 120, 'OFF-2026-000301', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006201', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6202, 1, 1, 20, 120, 'OFF-2026-000302', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006202', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, NULL, UTC_TIMESTAMP() - INTERVAL 1 MINUTE, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6203, 1, 1, 20, 120, 'OFF-2026-000303', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006203', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, '2026-01-05 10:00:00', '2026-01-04 10:00:00', NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6204, 1, 1, 20, 120, 'OFF-2026-000304', 'AWAITING_BUYER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006204', UTC_TIMESTAMP() - INTERVAL 8 DAY,
     UTC_TIMESTAMP() - INTERVAL 1 HOUR, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6205, 1, 1, 20, 120, 'OFF-2026-000305', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006205', UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, '2026-01-12 10:00:00', UTC_TIMESTAMP() - INTERVAL 1 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6206, 1, 1, 20, 120, 'OFF-2026-000306', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006206', UTC_TIMESTAMP() - INTERVAL 2 DAY,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, '2026-01-12 10:00:00', UTC_TIMESTAMP() - INTERVAL 1 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, '2026-01-06 10:00:00', '2026-01-05 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6207, 2, 9, 9, 901, 'OFF-2026-000307', 'AWAITING_BUYER', 150000, 'EUR', 'MONTHLY', 1, 2, 6,
     '00000000-0000-4000-8000-000000006207', UTC_TIMESTAMP() - INTERVAL 2 HOUR,
     UTC_TIMESTAMP() + INTERVAL 5 DAY, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

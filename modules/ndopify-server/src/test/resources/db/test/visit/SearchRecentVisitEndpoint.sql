-- 20: EXPIRED, floor expiry 2026-11-03 00:00 (created 2026-11-01 00:00 + 48h)
-- 21: EXPIRED, requested slot later: expiry 2026-11-05 10:00
-- 22: COMPLETED, checked out 2026-11-04 12:00
-- 23: COMPLETED, checked out 2026-11-01 12:00 (old)
-- 24: CANCELLED, cancelled 2026-11-04 12:00 (non-grace status)
-- 25: CONFIRMED, scheduled 2026-12-01 10:00 (open)
-- 26: COMPLETED with NULL checked_out_at (never in grace)
-- 27: NULL status, requested 2026-11-01 10:00 (non-grace status, unaffected by ended-from)
-- 28: NO_SHOW, scheduled 2026-11-04 09:00 (non-grace status, unaffected by ended-from)
-- 30: agent 30's recent EXPIRED (other agent)
-- 90: tenant 2's recent EXPIRED (other tenant, another agent)
-- 91: tenant 2's recent EXPIRED on the caller's own agent 20 (other tenant, same agent)
INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, status, type,
    requested_at, scheduled_at, code, checked_in_at, checked_out_at, cancelled_by, cancellation_reason,
    cancelled_at, created_at
) VALUES
    (20, 1, 1, 1, 101, 20, 10, 'EXPIRED', 'ON_SITE', '2026-11-02 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (21, 1, 1, 1, 101, 20, 10, 'EXPIRED', 'ON_SITE', '2026-11-05 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (22, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-11-03 10:00:00', '2026-11-04 11:00:00', '1111', '2026-11-04 11:05:00', '2026-11-04 12:00:00', NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (23, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-10-31 10:00:00', '2026-11-01 11:00:00', '2222', '2026-11-01 11:05:00', '2026-11-01 12:00:00', NULL, NULL, NULL, '2026-10-30 00:00:00'),
    (24, 1, 1, 1, 101, 20, 10, 'CANCELLED', 'ON_SITE', '2026-11-01 10:00:00', '2026-12-02 10:00:00', NULL, NULL, NULL, 'CUSTOMER', 'Empêchement', '2026-11-04 12:00:00', '2026-11-01 00:00:00'),
    (25, 1, 1, 1, 101, 20, 10, 'CONFIRMED', 'ON_SITE', '2026-11-01 10:00:00', '2026-12-01 10:00:00', '3333', NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (26, 1, 1, 1, 101, 20, 10, 'COMPLETED', 'ON_SITE', '2026-11-01 10:00:00', '2026-11-04 09:00:00', '4444', '2026-11-04 09:05:00', NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (27, 1, 1, 1, 101, 20, 10, NULL, 'ON_SITE', '2026-11-01 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (28, 1, 1, 1, 101, 20, 10, 'NO_SHOW', 'ON_SITE', '2026-11-01 10:00:00', '2026-11-04 09:00:00', NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (30, 1, 6, 4, 109, 30, 10, 'EXPIRED', 'ON_SITE', '2026-11-04 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (90, 2, 9, 9, 901, 90, 90, 'EXPIRED', 'ON_SITE', '2026-11-04 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00'),
    (91, 2, 9, 9, 901, 20, 90, 'EXPIRED', 'ON_SITE', '2026-11-04 10:00:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-01 00:00:00');

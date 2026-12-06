-- The offers behind the listings' activity line.
-- 101: two received offers (WITH_AGENT, WITH_OWNER) and four still on the buyer's side (DRAFT, AWAITING_BUYER,
--      BUYER_REFUSED, WITHDRAWN), so only the received ones count.
-- 102: a buyer-signed offer: #516's received set starts at the signature.
-- 103: none.
-- The last row is tenant 2's, pointing at listing 101: the tenant filter leaves it out of the count.
INSERT INTO T_OFFER(id, tenant_id, mandate_id, match_id, listing_id, number, status, created_at, modified_at) VALUES
    (8201, 1, 1, 1, 101, 'OFF-2026-000011', 'WITH_AGENT', NOW(), NOW()),
    (8202, 1, 1, 1, 101, 'OFF-2026-000012', 'WITH_OWNER', NOW(), NOW()),
    (8203, 1, 1, 1, 101, 'OFF-2026-000013', 'DRAFT', NOW(), NOW()),
    (8204, 1, 1, 1, 101, 'OFF-2026-000014', 'AWAITING_BUYER', NOW(), NOW()),
    (8205, 1, 1, 1, 101, 'OFF-2026-000015', 'BUYER_REFUSED', NOW(), NOW()),
    (8206, 1, 1, 1, 101, 'OFF-2026-000016', 'WITHDRAWN', NOW(), NOW()),
    (8207, 1, 1, 2, 102, 'OFF-2026-000017', 'BUYER_SIGNED', NOW(), NOW()),
    (8208, 2, 9, 9, 101, 'OFF-2026-000011', 'WITH_OWNER', NOW(), NOW());

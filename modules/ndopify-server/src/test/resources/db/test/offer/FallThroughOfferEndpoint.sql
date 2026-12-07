-- On top of OfferEndpoint.sql, AnswerOfferEndpoint.sql, HandoffOfferEndpoint.sql and OwnerAnswerEndpoint.sql: the
-- accepted deal a fall-through ends (6006: search 1, listing 120, match 20), the competitors the acceptance closed, and
-- tenant 2's accepted deal, which tenant 1 must never reach.

-- 6006 was accepted by the owner: both mandates of its deal are under offer, approved on a fixed date
UPDATE T_MANDATE SET status = 'UNDER_OFFER', approved_at = '2026-01-05 08:00:00' WHERE id IN (1, 20);
UPDATE T_OFFER SET status = 'OWNER_APPROVED', closed_at = NULL WHERE id = 6006;

-- The competitors of the acceptance are closed, and stay closed after the fall-through
UPDATE T_OFFER SET status = 'CLOSED_BY_ACCEPTANCE', close_reason = 'OTHER_OFFER_ACCEPTED',
                   closed_at = '2026-01-16 10:00:00'
WHERE id IN (6001, 6003, 6005, 6102);
UPDATE T_OFFER SET status = 'WITHDRAWN' WHERE id = 6101;

-- The owner's own signature on 6006, beside the buyer's OwnerAnswerEndpoint.sql gives it
INSERT INTO T_OFFER_SIGNATURE(
    id, tenant_id, offer_id, role, decision, party_id, legal_name, legal_email, decided_at, ip_address, user_agent,
    signature_salt, signature_hash, qr_code_url
) VALUES
    (4, 1, 6006, 'OWNER', 'SIGNED', 102, 'Synthetic Owner', 'owner@example.com', '2026-01-15 14:00:00',
     '192.168.1.11', 'Mozilla/5.0 (Synthetic)', 'fedcba9876543210fedcba9876543210',
     'eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee',
     'https://storage.example.com/offer/qr-6006-owner.png');

-- Tenant 2's accepted deal (search 9, listing 901): its agent is not tenant 1's
UPDATE T_MANDATE SET status = 'UNDER_OFFER' WHERE id IN (9, 99);
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, forwarded_at, transmitted_at, closed_at,
    link_id, sent_at, deadline, version, created_at, modified_at
) VALUES
    (6305, 2, 9, 9, 901, 'OFF-2026-000305', 'OWNER_APPROVED', 120000, 'EUR', 'MONTHLY', 1, 2, 12, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006305', '2026-01-10 10:00:00', '2099-01-17 10:00:00', 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00');

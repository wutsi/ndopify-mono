-- On top of OfferEndpoint.sql, AnswerOfferEndpoint.sql and HandoffOfferEndpoint.sql: the owner's sign-in (user 15, party
-- 102), the offers transmitted to him with their frozen content and links, and the competitors an acceptance closes.

INSERT INTO T_USER (id, email, deleted, created_at) VALUES
    (15, 'owner@example.com', false, '2024-06-10 00:00:00');

INSERT INTO T_MEMBERSHIP (id, tenant_id, user_id, party_id, deleted) VALUES
    (15, 1, 15, 102, false);

-- 6006: transmitted to the owner, with the frozen terms and one announced document. Its content hash is the real
-- OfferHasher.contentHash of those terms and that snapshot.
UPDATE T_OFFER SET
    content_hash = '8292f895c3cfb308c7fb54dd7cf7bb8c06fd615c1786b1108105ca20aea4ed71',
    snapshot = '{"documents":[{"type":"PAY_SLIP","title":"Bulletin de paie synthetique","fields":[{"key":"grossSalary","value":"500000"}]}]}'
WHERE id = 6006;

-- 6101: a draft holding listing 120 (an acceptance closes it too)
-- 6102: a second offer transmitted to the same owner on the same listing (the two-approval race)
INSERT INTO T_OFFER(
    id, tenant_id, mandate_id, match_id, listing_id, number, status, price, currency_code, price_periodicity_type,
    advance_rent, security_deposit, lease_term, earnest_money, comment, forwarded_at, transmitted_at, closed_at,
    link_id, sent_at, deadline, content_hash, snapshot, version, created_at, modified_at
) VALUES
    (6101, 1, 1, 20, 120, 'OFF-2026-000207', 'DRAFT', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0,
     '2026-01-02 00:00:00', '2026-01-02 00:00:00'),
    (6102, 1, 1, 20, 120, 'OFF-2026-000206', 'WITH_OWNER', 150000, 'XAF', 'MONTHLY', 1, 2, 6, NULL,
     'Offre synthetique', '2026-01-12 10:00:00', '2026-01-13 10:00:00', NULL,
     '00000000-0000-4000-8000-000000006102', '2026-01-10 10:00:00', '2099-01-17 10:00:00',
     '601ba87f835d682a03314e274e06792300e389e47f10c27d59a25eb25b20a93a',
     '{"documents":[{"type":"PAY_SLIP","title":"Bulletin de paie synthetique","fields":[{"key":"grossSalary","value":"500000"}]}]}',
     0, '2026-01-02 00:00:00', '2026-01-02 00:00:00');

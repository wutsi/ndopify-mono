-- #518: the owner has a deadline to answer an offer transmitted to him. Additive and nullable: the previous release
-- ignores the column, and an offer that never reached the owner has none.
ALTER TABLE T_OFFER
  ADD COLUMN owner_deadline DATETIME NULL;

-- The offers already with the owner when this releases: seven days from their transmission, the deployed default
-- (`ndopify.offer.owner.ttl-days: 7`, no profile overrides it). Past-due ones are expired by the next job run. A
-- deployment with another value is a separate change.
UPDATE T_OFFER
SET owner_deadline = DATE_ADD(transmitted_at, INTERVAL 7 DAY)
WHERE status = 'WITH_OWNER' AND transmitted_at IS NOT NULL AND owner_deadline IS NULL;

-- The expiry job's owner-stage scan, bounded and ordered by the deadline
CREATE INDEX I_OFFER_status_owner_deadline ON T_OFFER(tenant_id, status, owner_deadline);

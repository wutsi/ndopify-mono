-- #518: the owner has a deadline to answer an offer transmitted to him. Additive and nullable: the previous release
-- ignores the column, and an offer that never reached the owner has none.
ALTER TABLE T_OFFER
  ADD COLUMN owner_deadline DATETIME NULL;

-- The expiry job's owner-stage scan, bounded and ordered by the deadline
CREATE INDEX I_OFFER_status_owner_deadline ON T_OFFER(tenant_id, status, owner_deadline);

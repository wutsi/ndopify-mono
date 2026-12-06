-- #516: a buyer-signed offer is handed to the listing's agent and its owner, who accepts or refuses it. Additive and
-- nullable: the previous release ignores the new columns, and an offer that never crossed the handoff has none of them

-- The handoff's timestamps, and how a handoff closed without an answer (another offer accepted...)
ALTER TABLE T_OFFER
  ADD COLUMN forwarded_at   DATETIME NULL,
  ADD COLUMN transmitted_at DATETIME NULL,
  ADD COLUMN closed_at      DATETIME NULL,
  ADD COLUMN close_reason   VARCHAR(50) NULL;

-- B's received thread on a listing, and the acceptance's closures of the buyer's other offers
CREATE INDEX I_OFFER_listing_status ON T_OFFER(tenant_id, listing_id, status);
CREATE INDEX I_OFFER_mandate_status ON T_OFFER(tenant_id, mandate_id, status);

-- The owner's answer to an offer, and a refusal the listing's agent relayed on his behalf
ALTER TABLE T_OFFER_SIGNATURE
  ADD COLUMN reason              VARCHAR(50) NULL,
  ADD COLUMN relayed             BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN relayed_by_agent_id BIGINT NULL,
  ADD COLUMN relayed_by_name     VARCHAR(255) NULL;

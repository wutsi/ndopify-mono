-- #521: an offer the owner answered has one final PDF, e-mailed to both customers. Additive and nullable: the
-- previous release ignores the new columns, and an offer never answered has none of them.
ALTER TABLE T_OFFER
  ADD COLUMN final_pdf_path VARCHAR(1000) NULL,
  ADD COLUMN final_pdf_hash CHAR(64) NULL,
  ADD COLUMN final_pdf_at   DATETIME NULL;

-- A prefix: the path is longer than MySQL's maximum index key in utf8mb4, and the job only asks which offers
-- have none yet
CREATE INDEX I_OFFER_final_pdf ON T_OFFER(tenant_id, final_pdf_path(255));

-- The catch-up job's selection: an owner's answers by date whose offer has no final PDF yet
CREATE INDEX I_OFFER_SIGNATURE_owner ON T_OFFER_SIGNATURE(tenant_id, role, decided_at);

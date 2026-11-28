-- #402: why the last extraction failed, kept for support only. Never exposed in the DTO nor a page; cleared with the
-- extraction (claim, requeue, page change) and on success. Existing rows stay NULL: no backfill.
ALTER TABLE T_MANDATE_DOCUMENT ADD COLUMN failure_reason VARCHAR(1000) DEFAULT NULL;

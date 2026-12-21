-- #835: the visit fee moves from the contract to the mandate, and each visit keeps its own.
ALTER TABLE T_MANDATE
    ADD COLUMN visit_fee_amount BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN visit_fee_currency VARCHAR(3) NOT NULL DEFAULT '';

ALTER TABLE T_VISIT
    ADD COLUMN visit_fee_amount BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN visit_fee_currency VARCHAR(3) NOT NULL DEFAULT '';

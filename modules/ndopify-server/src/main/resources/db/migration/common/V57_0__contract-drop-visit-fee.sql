-- #836: the contract half of #835's move. The visit fee lives on the mandate (T_MANDATE) and on each visit
-- (T_VISIT) since #835, whose backfill copied every contract's fee; nothing reads or writes these columns any more.
ALTER TABLE T_CONTRACT
    DROP COLUMN visit_fee_amount,
    DROP COLUMN visit_fee_currency;

-- #519: A declares an accepted deal sans suite. Additive and nullable: the previous release ignores the columns, and an
-- offer that never fell through has neither. The offer keeps its OWNER_APPROVED status; closed_at + close_reason
-- ('FALL_THROUGH') record the end, the reason and the précisions what A declared.
ALTER TABLE T_OFFER
  ADD COLUMN fall_through_reason VARCHAR(50) NULL,
  ADD COLUMN fall_through_comment VARCHAR(1000) NULL;

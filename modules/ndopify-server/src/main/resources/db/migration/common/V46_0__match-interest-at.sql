ALTER TABLE T_MATCH ADD COLUMN interest_at DATETIME DEFAULT NULL;
ALTER TABLE T_MATCH ADD INDEX IDX_MATCH_interest_nudge (status, interest_at, agent_visit_nudged_at);

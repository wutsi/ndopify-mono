-- #889: the auto-renewal option chosen at contract send (PRD-007), off by default; existing contracts keep it off.
ALTER TABLE T_CONTRACT
    ADD COLUMN auto_renewal BOOLEAN NOT NULL DEFAULT false;

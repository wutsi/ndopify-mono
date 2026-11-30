ALTER TABLE T_CONTRACT
    ADD COLUMN commission_rate_percent DECIMAL(5,2) NULL;

UPDATE T_CONTRACT
    SET commission_rate_percent = commission_rate
    WHERE commission_rate IS NOT NULL;

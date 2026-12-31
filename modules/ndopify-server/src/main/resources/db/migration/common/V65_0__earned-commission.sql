-- #941 (PRD-009 §5.1): each closed mandate whose contract states a rate records its agent's Earned commission at
-- Closing. One insert-only row per closed mandate (frozen: nothing ever updates it); a mandate without a rate has
-- none. Additive: no existing row changes.
CREATE TABLE T_EARNED_COMMISSION (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_id BIGINT NOT NULL,
    mandate_id BIGINT NOT NULL,
    agent_id BIGINT NOT NULL,
    listing_type VARCHAR(30) NOT NULL,
    closed_at DATETIME NOT NULL,
    commission_rate DECIMAL(5,2) NOT NULL,
    base BIGINT NOT NULL,
    lease_term INT DEFAULT NULL,
    currency_code VARCHAR(3) NOT NULL,
    commission_amount BIGINT NOT NULL,
    co_brokerage_rate INT DEFAULT NULL,
    co_brokerage_share BIGINT DEFAULT NULL,
    earned_amount BIGINT NOT NULL,
    UNIQUE (tenant_id, mandate_id),
    CONSTRAINT FK_EARNED_COMMISSION_tenant FOREIGN KEY (tenant_id) REFERENCES T_TENANT(id),
    CONSTRAINT FK_EARNED_COMMISSION_mandate FOREIGN KEY (mandate_id) REFERENCES T_MANDATE(id),
    CONSTRAINT FK_EARNED_COMMISSION_agent FOREIGN KEY (agent_id) REFERENCES T_AGENT(id),
    PRIMARY KEY (id)
) ENGINE = InnoDB;

CREATE INDEX I_EARNED_COMMISSION_agent_closed
    ON T_EARNED_COMMISSION(tenant_id, agent_id, listing_type, closed_at);

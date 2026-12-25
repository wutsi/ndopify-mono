-- #890: one row per past contract renewal (PRD-007); existing contracts keep no history.
CREATE TABLE T_CONTRACT_RENEWAL(
  id          VARCHAR(36) NOT NULL,
  tenant_id   BIGINT NOT NULL DEFAULT 1,
  contract_id VARCHAR(36) NOT NULL,
  renewed_at  DATETIME NOT NULL,
  valid_until DATETIME NOT NULL,
  created_at  DATETIME NOT NULL DEFAULT NOW(),

  CONSTRAINT FK_CONTRACT_RENEWAL_contract FOREIGN KEY(contract_id) REFERENCES T_CONTRACT(id),
  CONSTRAINT FK_CONTRACT_RENEWAL_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX I_CONTRACT_RENEWAL_contract ON T_CONTRACT_RENEWAL(tenant_id, contract_id);

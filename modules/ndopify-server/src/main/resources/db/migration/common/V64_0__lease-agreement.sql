-- #934: the fields the listing Agent enters on a Lease agreement, keyed by its Contract (PRD-008). One row per
-- Lease agreement; the Contract row itself gains no lease column.
CREATE TABLE T_LEASE_AGREEMENT(
  contract_id           VARCHAR(36) NOT NULL,
  tenant_id             BIGINT NOT NULL,
  mandate_id            BIGINT NOT NULL,
  offer_id              BIGINT NOT NULL,
  lease_start_date      DATE NULL,
  owner_id_type         VARCHAR(30) NULL,
  owner_id_number       VARCHAR(100) NULL,
  renter_id_type        VARCHAR(30) NULL,
  renter_id_number      VARCHAR(100) NULL,
  permitted_use         TEXT NULL,
  restrictions          TEXT NULL,
  taxes_bearer          VARCHAR(30) NULL,
  upkeep_bearer         VARCHAR(30) NULL,
  structure_bearer      VARCHAR(30) NULL,
  alterations_bearer    VARCHAR(30) NULL,
  utilities_bearer      VARCHAR(30) NULL,
  special_conditions    TEXT NULL,

  CONSTRAINT FK_LEASE_AGREEMENT_contract FOREIGN KEY(contract_id) REFERENCES T_CONTRACT(id),
  CONSTRAINT FK_LEASE_AGREEMENT_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_LEASE_AGREEMENT_mandate FOREIGN KEY(mandate_id) REFERENCES T_MANDATE(id),
  CONSTRAINT FK_LEASE_AGREEMENT_offer FOREIGN KEY(offer_id) REFERENCES T_OFFER(id),
  PRIMARY KEY(contract_id)
) ENGINE = InnoDB;

CREATE INDEX I_LEASE_AGREEMENT_offer ON T_LEASE_AGREEMENT(tenant_id, offer_id);
CREATE INDEX I_LEASE_AGREEMENT_mandate ON T_LEASE_AGREEMENT(tenant_id, mandate_id);

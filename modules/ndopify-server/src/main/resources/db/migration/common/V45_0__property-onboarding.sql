ALTER TABLE T_MANDATE
    ADD COLUMN attestation_text VARCHAR(255) DEFAULT NULL,
    ADD COLUMN attestation_at DATETIME DEFAULT NULL,
    ADD COLUMN attestation_source VARCHAR(30) DEFAULT NULL;

CREATE TABLE T_ONBOARDING_DRAFT(
  id                BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT NOT NULL,
  agent_id          BIGINT NOT NULL,
  version           BIGINT NOT NULL DEFAULT 0,
  step              VARCHAR(30) NOT NULL,
  editing           BOOLEAN NOT NULL DEFAULT false,
  property_type     VARCHAR(30) DEFAULT NULL,
  city_id           BIGINT DEFAULT NULL,
  neighborhood_id   BIGINT DEFAULT NULL,
  rooms             VARCHAR(10) DEFAULT NULL,
  bathrooms         INT DEFAULT NULL,
  area              INT DEFAULT NULL,
  price             BIGINT DEFAULT NULL,
  security_deposit  INT DEFAULT NULL,
  advance_rent      INT DEFAULT NULL,
  lease_term        INT DEFAULT NULL,
  available_from    DATE DEFAULT NULL,
  owner_first_name  VARCHAR(255) DEFAULT NULL,
  owner_last_name   VARCHAR(255) DEFAULT NULL,
  owner_email       VARCHAR(255) DEFAULT NULL,
  owner_whatsapp    VARCHAR(30) DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT NOW(),
  modified_at       DATETIME NOT NULL DEFAULT NOW(),

  -- One active draft per agent of a tenant
  UNIQUE (tenant_id, agent_id),

  CONSTRAINT FK_ONBOARDING_DRAFT_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_ONBOARDING_DRAFT_agent FOREIGN KEY(agent_id) REFERENCES T_AGENT(id),
  CONSTRAINT FK_ONBOARDING_DRAFT_city FOREIGN KEY(city_id) REFERENCES T_LOCATION(id),
  CONSTRAINT FK_ONBOARDING_DRAFT_neighborhood FOREIGN KEY(neighborhood_id) REFERENCES T_LOCATION(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX I_ONBOARDING_DRAFT_tenant_modified ON T_ONBOARDING_DRAFT(tenant_id, modified_at);

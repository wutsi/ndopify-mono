CREATE TABLE T_AGENT_CONVERSATION(
  id                BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT NOT NULL,
  agent_id          BIGINT NOT NULL,
  mandate_id        BIGINT NOT NULL,
  subject           VARCHAR(255) NOT NULL,
  message_id        VARCHAR(255) DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT NOW(),
  modified_at       DATETIME NOT NULL DEFAULT NOW() ON UPDATE NOW(),

  -- One conversation per agent and mandate: two agents offered the same mandate have one row each
  UNIQUE (agent_id, mandate_id),

  CONSTRAINT FK_AGENT_CONVERSATION_agent FOREIGN KEY(agent_id) REFERENCES T_AGENT(id),
  CONSTRAINT FK_AGENT_CONVERSATION_mandate FOREIGN KEY(mandate_id) REFERENCES T_MANDATE(id),
  CONSTRAINT FK_AGENT_CONVERSATION_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

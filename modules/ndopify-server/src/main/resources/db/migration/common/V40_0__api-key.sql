CREATE TABLE T_API_KEY(
  id           BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id    BIGINT NOT NULL,
  user_id      BIGINT NOT NULL,
  label        VARCHAR(100) NOT NULL,
  secret_hash  VARCHAR(64) NOT NULL,
  scope        VARCHAR(30) NOT NULL,
  expires_at   DATETIME NOT NULL,
  revoked_at   DATETIME,
  created_at   DATETIME NOT NULL DEFAULT NOW(),
  UNIQUE(tenant_id, secret_hash),
  CONSTRAINT FK_API_KEY_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_API_KEY_user FOREIGN KEY(user_id) REFERENCES T_USER(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX IDX_API_KEY_user ON T_API_KEY(user_id);

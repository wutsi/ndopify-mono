-- #358: the connection code becomes a hashed single-use link token, and failed attempts are counted.
ALTER TABLE T_AGENT_TELEGRAM MODIFY code VARCHAR(64) DEFAULT NULL;

CREATE TABLE T_AGENT_TELEGRAM_ATTEMPT(
  id                BIGINT NOT NULL AUTO_INCREMENT,
  chat_id           BIGINT NOT NULL,
  failed_attempts   INT NOT NULL DEFAULT 0,
  locked_until      DATETIME DEFAULT NULL,
  last_attempt_at   DATETIME DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT NOW(),
  modified_at       DATETIME NOT NULL DEFAULT NOW() ON UPDATE NOW(),

  -- chat_id = 0 is the global counter: every chat's failures also count there.
  UNIQUE (chat_id),
  PRIMARY KEY(id)
);

INSERT INTO T_AGENT_TELEGRAM_ATTEMPT(chat_id) VALUES (0);

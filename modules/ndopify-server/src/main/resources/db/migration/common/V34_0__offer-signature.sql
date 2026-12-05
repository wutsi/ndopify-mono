-- #515: an offer is sent to its buyer, who signs or refuses it. Additive and nullable: the previous release ignores
-- the new columns, and a DRAFT (every row so far) has none of them

-- The send: the buyer's random link (never the numeric id), its deadline, the closings, and what was frozen
ALTER TABLE T_OFFER
  ADD COLUMN link_id       CHAR(36) NULL,
  ADD COLUMN sent_at       DATETIME NULL,
  ADD COLUMN deadline      DATETIME NULL,
  ADD COLUMN withdrawn_at  DATETIME NULL,
  ADD COLUMN expired_at    DATETIME NULL,
  ADD COLUMN content_hash  CHAR(64) NULL,          -- SHA-256 of the frozen terms and figures, see OfferHasher
  ADD COLUMN snapshot      TEXT NULL,              -- The announced documents' projection at sending, see OfferSnapshot
  ADD CONSTRAINT UQ_OFFER_link UNIQUE (link_id);

-- The expiry job: the AWAITING_BUYER offers of a tenant past their deadline
CREATE INDEX I_OFFER_status_deadline ON T_OFFER(tenant_id, status, deadline);

-- One customer's answer to an offer, with its evidence: one row per role (BUYER now, OWNER in #516)
CREATE TABLE T_OFFER_SIGNATURE(
  id                      BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id               BIGINT NOT NULL DEFAULT 1,
  offer_id                BIGINT NOT NULL,

  role                    VARCHAR(30) DEFAULT NULL,
  decision                VARCHAR(30) DEFAULT NULL,
  party_id                BIGINT NOT NULL,
  legal_name              VARCHAR(255) NOT NULL DEFAULT '',
  legal_email             VARCHAR(255) NOT NULL DEFAULT '',
  decided_at              DATETIME NOT NULL,

  -- The evidence: stored only, never in a DTO nor a log
  ip_address              VARCHAR(45),
  user_agent              VARCHAR(1024),
  signature_salt          CHAR(32),

  -- A signature's public proof (the QR code opens the check page); none for a refusal
  signature_hash          CHAR(64),
  qr_code_url             TEXT,

  -- A refusal's Précisions
  comment                 VARCHAR(500),

  created_at              DATETIME DEFAULT NOW(),

  UNIQUE(offer_id, role),
  CONSTRAINT FK_OFFER_SIGNATURE_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_OFFER_SIGNATURE_offer FOREIGN KEY(offer_id) REFERENCES T_OFFER(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX I_OFFER_SIGNATURE_hash ON T_OFFER_SIGNATURE(tenant_id, offer_id, signature_hash);

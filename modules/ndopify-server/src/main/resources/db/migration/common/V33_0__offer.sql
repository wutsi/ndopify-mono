CREATE TABLE T_OFFER(
  id                      BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id               BIGINT NOT NULL DEFAULT 1,
  version                 BIGINT NOT NULL DEFAULT 0,

  mandate_id              BIGINT NOT NULL,
  match_id                BIGINT NOT NULL,
  listing_id              BIGINT NOT NULL,

  number                  VARCHAR(20) NOT NULL,
  status                  VARCHAR(30) DEFAULT NULL,

  price                   BIGINT NOT NULL DEFAULT -1,
  currency_code           VARCHAR(3) NOT NULL DEFAULT '',
  price_periodicity_type  VARCHAR(30) DEFAULT NULL,
  advance_rent            INT,
  security_deposit        INT,
  lease_term              INT,
  earnest_money           BIGINT,
  comment                 VARCHAR(1000),

  created_at              DATETIME DEFAULT NOW(),
  modified_at             DATETIME NOT NULL DEFAULT NOW() ON UPDATE NOW(),

  UNIQUE(tenant_id, number),
  CONSTRAINT FK_OFFER_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  CONSTRAINT FK_OFFER_mandate FOREIGN KEY(mandate_id) REFERENCES T_MANDATE(id),
  CONSTRAINT FK_OFFER_match FOREIGN KEY(match_id) REFERENCES T_MATCH(id),
  CONSTRAINT FK_OFFER_listing FOREIGN KEY(listing_id) REFERENCES T_LISTING(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;

CREATE INDEX I_OFFER_mandate ON T_OFFER(tenant_id, mandate_id);
CREATE INDEX I_OFFER_match ON T_OFFER(tenant_id, match_id);
CREATE INDEX I_OFFER_mandate_listing ON T_OFFER(tenant_id, mandate_id, listing_id);

-- The mandate documents an offer announces, by id: the offer never copies their pages, paths or figures
CREATE TABLE T_OFFER_DOCUMENT(
  offer_id                BIGINT NOT NULL,
  document_id             BIGINT NOT NULL,

  -- A deleted offer takes its rows; a deleted mandate document leaves the offer without it
  CONSTRAINT FK_OFFER_DOCUMENT_offer FOREIGN KEY(offer_id) REFERENCES T_OFFER(id) ON DELETE CASCADE,
  CONSTRAINT FK_OFFER_DOCUMENT_document FOREIGN KEY(document_id) REFERENCES T_MANDATE_DOCUMENT(id) ON DELETE CASCADE,
  PRIMARY KEY(offer_id, document_id)
) ENGINE = InnoDB;

-- Last offer number of each tenant and year (ex: OFF-2026-000042), see OfferNumberGenerator
CREATE TABLE T_OFFER_SEQUENCE(
  tenant_id               BIGINT NOT NULL,
  year                    INT NOT NULL,
  value                   BIGINT NOT NULL,

  CONSTRAINT FK_OFFER_SEQUENCE_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  PRIMARY KEY(tenant_id, year)
) ENGINE = InnoDB;

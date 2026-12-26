-- #920: an offer's two e-mails are sent again until they leave (the retry job) or by the Agent (Renvoyer l'e-mail).
-- Additive and nullable: the previous release ignores the columns, and an offer already sent or transmitted counts as
-- already e-mailed to its buyer / owner, so the retry does not duplicate older offers (the Agent's resend covers a
-- customer who did not receive it).
ALTER TABLE T_OFFER
  ADD COLUMN buyer_email_sent_at    DATETIME NULL,
  ADD COLUMN buyer_email_attempt_at DATETIME NULL,
  ADD COLUMN owner_email_sent_at    DATETIME NULL,
  ADD COLUMN owner_email_attempt_at DATETIME NULL;

UPDATE T_OFFER
SET buyer_email_sent_at = sent_at
WHERE sent_at IS NOT NULL AND buyer_email_sent_at IS NULL;

UPDATE T_OFFER
SET owner_email_sent_at = transmitted_at
WHERE transmitted_at IS NOT NULL AND owner_email_sent_at IS NULL;

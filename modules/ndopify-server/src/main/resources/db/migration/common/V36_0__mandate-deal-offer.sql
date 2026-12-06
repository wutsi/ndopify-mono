-- The deal's record: the accepted offer both mandates closed on (#520). Additive and nullable: the previous release
-- ignores it, and a mandate closed before offers recorded it keeps no offer. The legacy deal_match_id / deal_outside
-- columns stay until their own destructive story (DATA-6).
ALTER TABLE T_MANDATE ADD COLUMN deal_offer_id BIGINT NULL;

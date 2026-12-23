-- #865: the legacy e-mail conversation schema (V18_4, V19_1 and V28_0). #856 removed every reader and writer;
-- nothing has read or written it since.
DROP TABLE IF EXISTS T_AGENT_CONVERSATION;

ALTER TABLE T_MANDATE
    DROP COLUMN conversation_subject,
    DROP COLUMN conversation_message_id;

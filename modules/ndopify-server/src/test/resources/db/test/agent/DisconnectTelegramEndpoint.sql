-- The signed-in agent's chat is linked, with a pending link token.
INSERT INTO T_AGENT_TELEGRAM(tenant_id, agent_id, chat_id, linked_at, code, code_expires_at)
VALUES (
    1, 1, 555, NOW(),
    '834b6e67aab8d76ccef4846478052cf0737a3107973ec19c7b7ec9dd1b1cf304',
    DATE_ADD(UTC_TIMESTAMP(), INTERVAL 10 MINUTE)
);

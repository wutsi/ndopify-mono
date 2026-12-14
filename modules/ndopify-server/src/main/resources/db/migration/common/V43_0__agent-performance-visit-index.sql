-- The agent performance read counts one agent's visits in a period, grouped by the listing's transaction type.
CREATE INDEX I_VISIT_agent_created ON T_VISIT(tenant_id, agent_id, created_at);

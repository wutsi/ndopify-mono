-- #941: one Earned commission row per Tenant: (tenant 1, mandate 1, agent 20) and (tenant 2, mandate 99, agent 90).
INSERT INTO T_EARNED_COMMISSION(
    id, tenant_id, mandate_id, agent_id, listing_type, closed_at, commission_rate, base, lease_term, currency_code,
    commission_amount, co_brokerage_rate, co_brokerage_share, earned_amount
) VALUES
    (1, 1, 1, 20, 'RENTAL', '2026-12-28 10:00:00', 8.33, 2940000, 12, 'XAF', 245000, 50, 123000, 368000),
    (2, 2, 99, 90, 'RENTAL', '2026-12-28 10:00:00', 1.00, 100000, NULL, 'EUR', 1000, NULL, NULL, 1000);

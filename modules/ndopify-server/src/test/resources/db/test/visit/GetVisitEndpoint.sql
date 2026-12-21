-- 1: ON_SITE, confirmed   2: VIDEO, confirmed   3: requested   4: another customer's   9: another tenant
INSERT INTO T_VISIT(
    id, tenant_id, match_id, mandate_id, listing_id, agent_id, customer_id, visit_fee_amount, visit_fee_currency, status, type,
    requested_at, scheduled_at, code, created_at, agent_comment
) VALUES
    (1, 1, 1, 1, 101, 20, 10, 5000, 'XAF', 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-01 10:00:00', '1234', '2026-10-01 10:00:00', 'Client en retard'),
    (2, 1, 2, 1, 102, 20, 10, 5000, 'XAF', 'CONFIRMED', 'VIDEO',
     '2026-10-01 10:00:00', '2026-12-01 11:00:00', '5678', '2026-10-01 10:00:00', NULL),
    (3, 1, 3, 1, 103, 20, 10, 5000, 'XAF', 'REQUESTED', 'ON_SITE',
     '2026-10-01 10:00:00', NULL, NULL, '2026-10-01 10:00:00', NULL),
    (4, 1, 5, 2, 101, 20, 11, 0, '', 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-02 10:00:00', '9999', '2026-10-01 10:00:00', NULL),
    (9, 2, 9, 9, 901, 90, 90, 0, '', 'CONFIRMED', 'ON_SITE',
     '2026-10-01 10:00:00', '2026-12-01 10:00:00', '0000', '2026-10-01 10:00:00', NULL);

-- Mandate 1's fee changed to 8 000 XAF after its visits were created; mandate 2 has none
INSERT INTO T_CONTRACT(id, tenant_id, number, type, status, duration_months, created_at)
VALUES ('c-1', 1, 'MNDT-2024-000001', 'SEARCH', 'SIGNED', 6, '2024-05-20 00:00:00');

UPDATE T_MANDATE SET contract_id = 'c-1', visit_fee_amount = 8000, visit_fee_currency = 'XAF' WHERE id = 1;

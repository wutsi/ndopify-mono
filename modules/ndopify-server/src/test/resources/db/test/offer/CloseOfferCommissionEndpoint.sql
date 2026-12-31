-- #941: the two Deals' mandate contracts and their rates on top of OfferEndpoint.sql, HandoffOfferEndpoint.sql and
-- CloseOfferEndpoint.sql. 6300 (search 1, listing 20): co-brokered rental, 245 000 x 12 at 8.33 %, 50 % share;
-- 6301 (search 5, listing 17): same-Agent (20) sale at 5 %.
INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, duration_months, commission_rate, commission_rate_percent
) VALUES
    ('ctr-941-1', 1, 'MNDT-2026-009101', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-1.html', 12, 8, 8.33),
    ('ctr-941-20', 1, 'MNDT-2026-009120', 'LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-20.html', 12, 8, 8.33),
    ('ctr-941-5', 1, 'MNDT-2026-009105', 'SALE_SEARCH', 'SIGNED', 'https://cdn.ndopify.com/941-5.html', 6, 5, 5.00),
    ('ctr-941-17', 1, 'MNDT-2026-009117', 'SALE_LISTING', 'SIGNED', 'https://cdn.ndopify.com/941-17.html', 6, 5, 5.00);

UPDATE T_MANDATE SET contract_id = 'ctr-941-1' WHERE id = 1;
UPDATE T_MANDATE SET contract_id = 'ctr-941-20' WHERE id = 20;
UPDATE T_MANDATE SET contract_id = 'ctr-941-5' WHERE id = 5;
UPDATE T_MANDATE SET contract_id = 'ctr-941-17' WHERE id = 17;

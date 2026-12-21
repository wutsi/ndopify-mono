-- #835: copies each contract's visit fee onto its mandate, then each mandate's fee onto its visits.
-- Re-runnable: it fills only a fee never set (a blank currency), and every write of the new action stores a currency.
UPDATE T_MANDATE m
    JOIN T_CONTRACT c ON c.id = m.contract_id AND c.tenant_id = m.tenant_id
    JOIN T_TENANT t ON t.id = m.tenant_id
SET m.visit_fee_amount = c.visit_fee_amount,
    m.visit_fee_currency = IF(c.visit_fee_currency = '', t.currency_code, c.visit_fee_currency)
WHERE m.visit_fee_currency = '' AND c.visit_fee_amount > 0;

UPDATE T_VISIT v
    JOIN T_MANDATE m ON m.id = v.mandate_id AND m.tenant_id = v.tenant_id
SET v.visit_fee_amount = m.visit_fee_amount, v.visit_fee_currency = m.visit_fee_currency
WHERE v.visit_fee_currency = '' AND m.visit_fee_currency <> '';

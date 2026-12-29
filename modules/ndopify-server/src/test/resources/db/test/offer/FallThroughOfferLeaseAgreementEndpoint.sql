-- On top of FallThroughOfferEndpoint.sql: the accepted Offer 6006's Lease agreement (ctr-lease-6006), awaiting
-- signature with the Owner signed and the Renter pending. Every value is synthetic.

INSERT INTO T_CONTRACT(
    id, tenant_id, number, type, status, content_url, content_hash, duration_months, auto_renewal,
    signature_requested_at, signature_deadline, created_at, version
) VALUES
    ('ctr-lease-6006', 1, 'BAIL-2020-000100', 'LEASE_AGREEMENT', 'PENDING_SIGNATURE',
     'https://storage.example.com/lease/ctr-lease-6006.html',
     'cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc',
     12, false, '2026-01-16 00:00:00', '2026-01-23 00:00:00', '2026-01-16 00:00:00', 0);

INSERT INTO T_CONTRACT_PARTY(
    id, tenant_id, contract_id, party_id, role, legal_name, legal_email, signature_required, signed, ip_address,
    user_agent, signed_at
) VALUES
    ('cp-owner-6006', 1, 'ctr-lease-6006', 102, 'OWNER', 'Synthetic Owner', 'owner@example.com', true, true, '10.0.0.4',
     'Mozilla/5.0', '2026-01-17 00:00:00'),
    ('cp-renter-6006', 1, 'ctr-lease-6006', 100, 'RENTER', 'Synthetic Customer', 'customer@example.com', true, false,
     NULL, NULL, NULL),
    ('cp-agent-6006', 1, 'ctr-lease-6006', 200, 'AGENT', 'Kim Possible', 'kim.possible@example.com', false, false,
     '10.0.0.1', 'Mozilla/5.0', NULL);

INSERT INTO T_LEASE_AGREEMENT(
    contract_id, tenant_id, mandate_id, offer_id, lease_start_date, owner_id_type, owner_id_number, renter_id_type,
    renter_id_number, permitted_use, restrictions, taxes_bearer, upkeep_bearer, structure_bearer, alterations_bearer,
    utilities_bearer, special_conditions
) VALUES
    ('ctr-lease-6006', 1, 20, 6006, '2026-03-01', 'NATIONAL_ID', 'FICTIF-000101', 'PASSPORT', 'FICTIF-000102',
     'Habitation principale', 'Aucun commerce ni activite professionnelle dans le bien.', 'RENTER', 'RENTER', 'OWNER',
     'RENTER', 'RENTER', 'Conditions particulieres synthetiques.');

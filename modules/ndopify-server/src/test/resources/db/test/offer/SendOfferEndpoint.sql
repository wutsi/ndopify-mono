-- On top of OfferEndpoint.sql: the portal the buyer's e-mail links to, and the agent's WhatsApp for the reply button
UPDATE T_TENANT SET e_signature_portal_url = 'https://sign.ndopify.com', date_format = 'dd/MM/yyyy' WHERE id = 1;
UPDATE T_AGENT SET whatsapp_number = '+237699000001' WHERE id = 20;

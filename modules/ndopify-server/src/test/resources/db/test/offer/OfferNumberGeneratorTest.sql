-- Tenants only: the number generator is tenant-scoped and needs no other row
INSERT INTO T_TENANT(id, name, domain_name, locales, country_code, currency_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM', 'XAF'),
    (2, 'Autre', 'other.localhost', 'fr-CM', 'CM', 'EUR');

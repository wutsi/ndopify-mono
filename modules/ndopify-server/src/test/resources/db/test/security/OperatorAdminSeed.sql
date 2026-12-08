INSERT INTO T_TENANT(id, name, domain_name, locales, country_code) VALUES
    (1, 'Ndopify', 'localhost', 'fr-CM, en-CM', 'CM');

INSERT INTO T_ROLE(application_id, code)
SELECT id, 'admin' FROM T_APPLICATION WHERE code = 'admin-console';

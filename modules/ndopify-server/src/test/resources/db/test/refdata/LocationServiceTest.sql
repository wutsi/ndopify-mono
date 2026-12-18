INSERT INTO T_LOCATION (id, parent_fk, type, country, name, ascii_name)
    VALUES (237,        null,    'COUNTRY', 'CM', 'Cameroon',   'Cameroon'),
           (2370101,    237,     'CITY', 'CM', 'Yaoundé',    'Yaounde'),
           (2370201,    237,     'CITY', 'CM', 'Douala',     'Douala'),
           (237010101,  2370101, 'NEIGHBORHOOD', 'CM', 'Bastos',     'Bastos'),
           (237010102,  2370101, 'NEIGHBORHOOD', 'CM', 'Biyem-Assi', 'Biyem-Assi'),
           (237010103,  2370101, 'NEIGHBORHOOD', 'CM', 'Ekié',       'Ekie'),
           (237010104,  2370101, 'NEIGHBORHOOD', 'CM', 'Ekoudou',    'Ekoudou'),
           (237010105,  2370101, 'NEIGHBORHOOD', 'CM', 'Nlongkak',   'Nlongkak'),
           (237020101,  2370201, 'NEIGHBORHOOD', 'CM', 'Akwa',       'Akwa'),
           (237020102,  2370201, 'NEIGHBORHOOD', 'CM', 'Bonapriso',  'Bonapriso'),
           (151,        null,    'COUNTRY', 'CA', 'Canada',     'Canada'),
           (151401,     151,     'CITY', 'CA', 'Montreal',   'Montreal'),
           (151401101,  151401,  'NEIGHBORHOOD', 'CA', 'Plateau',    'Plateau');

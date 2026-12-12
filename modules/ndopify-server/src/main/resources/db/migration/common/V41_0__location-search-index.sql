-- The city type-ahead filters UPPER(ascii_name) LIKE 'PREFIX%', UPPER(country) = ? and type IN (?).
-- A functional index on those exact expressions lets MySQL narrow to one country and its types before matching
-- the name prefix, instead of scanning every imported location of every country.
CREATE INDEX I_LOCATION_search ON T_LOCATION ((UPPER(country)), type, (UPPER(ascii_name)));

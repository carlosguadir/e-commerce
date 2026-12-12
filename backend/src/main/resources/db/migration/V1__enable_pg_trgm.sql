-- Required for leading-wildcard product name search (GIN index on lower(name)).
CREATE EXTENSION IF NOT EXISTS pg_trgm;

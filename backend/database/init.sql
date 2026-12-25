-- Runs once, when the PostgreSQL volume is created for the first time.
-- One schema per service (architecture.md 1.2). A service only uses its own schema.
CREATE SCHEMA IF NOT EXISTS documents;
CREATE SCHEMA IF NOT EXISTS analysis_cache;
CREATE SCHEMA IF NOT EXISTS deadlines;
CREATE SCHEMA IF NOT EXISTS locations;

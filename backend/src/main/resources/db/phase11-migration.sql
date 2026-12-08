-- ===========================================================================
-- AMTVM Phase 11 migration (existing databases only)
--
-- schema.sql uses CREATE TABLE IF NOT EXISTS, so it does not add new columns
-- to a database that already exists. Run this file once against the existing
-- `amtvm` database before starting the updated backend.
--
-- Fresh databases do not need this file: schema.sql already contains `shared`.
-- ===========================================================================

ALTER TABLE certificates
    ADD COLUMN shared TINYINT(1) NOT NULL DEFAULT 0 AFTER storage_path;

ALTER TABLE certificates
    ADD KEY idx_certificates_shared (shared);

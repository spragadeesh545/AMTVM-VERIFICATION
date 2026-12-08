-- ===========================================================================
-- AMTVM Phase 12 migration (existing databases only)
--
-- schema.sql uses CREATE TABLE IF NOT EXISTS, so it does not add new columns
-- to a database that already exists. Run this file once against the existing
-- `amtvm` database before starting the updated backend.
--
-- `library_document` marks a certificate that an administrator added to the
-- shared library. It survives `shared` being cleared, so a removed document
-- can still be listed, restored or deleted.
--
-- Fresh databases do not need this file: schema.sql already contains the column.
-- ===========================================================================

ALTER TABLE certificates
    ADD COLUMN library_document TINYINT(1) NOT NULL DEFAULT 0 AFTER shared;

-- Every document that is currently shared was added through the library.
UPDATE certificates
SET library_document = 1
WHERE shared = 1;

ALTER TABLE certificates
    ADD KEY idx_certificates_library (library_document);

-- ===========================================================================
-- AMTVM database schema (MySQL 8)
--
-- This file is the single source of truth for the database structure.
-- Every statement is idempotent, so it is safe to run on every startup.
-- Hibernate is configured with ddl-auto = none and must never alter this schema.
--
-- Table order matters: parents are created before children.
-- ===========================================================================

-- ---------------------------------------------------------------------------
-- 1. Roles
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
    id   BIGINT      NOT NULL AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_roles_name (name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 2. Users
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(60)  NOT NULL,
    email         VARCHAR(120) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    enabled        TINYINT(1)   NOT NULL DEFAULT 1,
    account_status VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    reviewed_by    BIGINT,
    reviewed_at    DATETIME,
    token_version  INT          NOT NULL DEFAULT 0,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_account_status (account_status),
    CONSTRAINT fk_users_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 3. User <-> Role (many-to-many)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 4. Institutions (trusted sources)
--
-- verification_channel records HOW this institution can be verified:
--   API     - an authorized institutional API exists (future work)
--   MANUAL  - an authorised staff portal / manual verification is required
--   NONE    - no reliable channel: results must be INCONCLUSIVE
-- The prototype never fabricates a trusted record when the channel is NONE.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS institutions (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    code                 VARCHAR(30)  NOT NULL,
    name                 VARCHAR(200) NOT NULL,
    type                 VARCHAR(30)  NOT NULL DEFAULT 'UNIVERSITY',
    city                 VARCHAR(80),
    state                VARCHAR(80),
    verification_channel VARCHAR(20)  NOT NULL DEFAULT 'NONE',
    active               TINYINT(1)   NOT NULL DEFAULT 1,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_institutions_code (code),
    KEY idx_institutions_active (active)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 5. Academic records (MOCK trusted data in the prototype)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS academic_records (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    institution_id  BIGINT       NOT NULL,
    register_number VARCHAR(40)  NOT NULL,
    student_name    VARCHAR(150) NOT NULL,
    course          VARCHAR(120) NOT NULL,
    department      VARCHAR(120),
    cgpa            DECIMAL(4, 2),
    passing_year    SMALLINT,
    certificate_id  VARCHAR(60),
    record_status   VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_record_institution_register (institution_id, register_number),
    KEY idx_record_register (register_number),
    CONSTRAINT fk_record_institution FOREIGN KEY (institution_id) REFERENCES institutions (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 6. Certificates (uploaded documents)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS certificates (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    uploaded_by       BIGINT,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename   VARCHAR(255) NOT NULL,
    content_type      VARCHAR(100) NOT NULL,
    file_size         BIGINT       NOT NULL,
    sha256_hash       CHAR(64)     NOT NULL,
    storage_path      VARCHAR(500) NOT NULL,
    -- shared = 1: added to the administrator's certificate library.
    -- Every verifier may open and verify it. shared = 0: a verifier's own upload
    -- or a library document whose access was removed.
    shared            TINYINT(1)   NOT NULL DEFAULT 0,
    -- library_document = 1: uploaded by an administrator into the library.
    -- It stays 1 after `shared` is cleared, so removed documents can be
    -- listed and restored instead of becoming unreachable.
    library_document  TINYINT(1)   NOT NULL DEFAULT 0,
    uploaded_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_certificates_sha256 (sha256_hash),
    KEY idx_certificates_uploaded_by (uploaded_by),
    KEY idx_certificates_shared (shared),
    KEY idx_certificates_library (library_document),
    CONSTRAINT fk_certificates_user FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 7. Verification requests
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS verification_requests (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    certificate_id  BIGINT      NOT NULL,
    requested_by    BIGINT      NOT NULL,
    institution_id  BIGINT,
    register_number VARCHAR(40),
    status          VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    decision        VARCHAR(30),
    trust_score     DECIMAL(5, 4),
    confidence      DECIMAL(5, 4),
    review_note     VARCHAR(500),
    reviewed_by     BIGINT,
    reviewed_at     DATETIME,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at    DATETIME,
    PRIMARY KEY (id),
    KEY idx_requests_requested_by (requested_by),
    KEY idx_requests_status (status),
    KEY idx_requests_created_at (created_at),
    KEY idx_requests_reviewed_by (reviewed_by),
    CONSTRAINT fk_requests_certificate FOREIGN KEY (certificate_id) REFERENCES certificates (id),
    CONSTRAINT fk_requests_user FOREIGN KEY (requested_by) REFERENCES users (id),
    CONSTRAINT fk_requests_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_requests_institution FOREIGN KEY (institution_id) REFERENCES institutions (id) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 8. Evidence results (one row per evidence source per request)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS evidence_results (
    id                      BIGINT      NOT NULL AUTO_INCREMENT,
    verification_request_id BIGINT      NOT NULL,
    evidence_type           VARCHAR(40) NOT NULL,
    available               TINYINT(1)  NOT NULL DEFAULT 1,
    status                  VARCHAR(30) NOT NULL,
    trust_value             DECIMAL(5, 4),
    weight                  DECIMAL(5, 4),
    explanation             TEXT,
    details                 JSON,
    created_at              DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_evidence_request (verification_request_id),
    CONSTRAINT fk_evidence_request FOREIGN KEY (verification_request_id) REFERENCES verification_requests (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 9. Trust vectors (the engine's full explainable output)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS trust_vectors (
    id                      BIGINT      NOT NULL AUTO_INCREMENT,
    verification_request_id BIGINT      NOT NULL,
    vector_json             JSON,
    conflicts_json          JSON,
    weights_json            JSON,
    final_score             DECIMAL(5, 4),
    confidence              DECIMAL(5, 4),
    decision                VARCHAR(30),
    model_version           VARCHAR(20) NOT NULL DEFAULT 'amtvm-1.0',
    created_at              DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_trust_vectors_request (verification_request_id),
    CONSTRAINT fk_trust_vectors_request FOREIGN KEY (verification_request_id) REFERENCES verification_requests (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 10. Verification reports
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS verification_reports (
    id                      BIGINT       NOT NULL AUTO_INCREMENT,
    verification_request_id BIGINT       NOT NULL,
    report_reference        VARCHAR(40)  NOT NULL,
    generated_by            BIGINT,
    generated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    file_path               VARCHAR(500),
    summary                 TEXT,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reports_reference (report_reference),
    UNIQUE KEY uk_reports_request (verification_request_id),
    CONSTRAINT fk_reports_request FOREIGN KEY (verification_request_id) REFERENCES verification_requests (id) ON DELETE CASCADE,
    CONSTRAINT fk_reports_user FOREIGN KEY (generated_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 11. Audit logs
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40),
    entity_id   BIGINT,
    details     TEXT,
    ip_address  VARCHAR(45),
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_user (user_id),
    KEY idx_audit_created_at (created_at),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 12. Password reset tokens
--
-- Only the SHA-256 hash of the token is stored. The raw token appears once in
-- the reset link. A token is single-use and expires after 30 minutes.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME    NOT NULL,
    used_at    DATETIME,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reset_token_hash (token_hash),
    KEY idx_reset_user (user_id),
    KEY idx_reset_expires (expires_at),
    CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

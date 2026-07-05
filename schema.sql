-- ============================================================================
-- Distributed Job Scheduling Platform — MySQL 8 Schema
-- Engine: InnoDB everywhere (required for row-level locking / SKIP LOCKED)
-- Charset: utf8mb4 everywhere
-- Tables are ordered strictly by FK dependency (parents before children) so
-- this script runs top-to-bottom with no forward references.
-- ============================================================================

SET default_storage_engine = InnoDB;
SET NAMES utf8mb4;

-- ============================================================================
-- 1. IDENTITY & ACCESS
-- ============================================================================

CREATE TABLE users (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    email               VARCHAR(255)    NOT NULL,
    password_hash       VARCHAR(255)    NOT NULL,
    full_name           VARCHAR(150)    NOT NULL,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    is_email_verified   BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB;

-- Global platform roles: ADMIN, USER
CREATE TABLE roles (
    id      TINYINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name    VARCHAR(50) NOT NULL,

    CONSTRAINT uq_roles_name UNIQUE (name)
) ENGINE=InnoDB;

CREATE TABLE user_roles (
    user_id     BIGINT UNSIGNED NOT NULL,
    role_id     TINYINT UNSIGNED NOT NULL,

    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE refresh_tokens (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT UNSIGNED NOT NULL,
    token_hash      VARCHAR(255)    NOT NULL,
    expires_at      DATETIME(3)     NOT NULL,
    revoked_at      DATETIME(3)     NULL,
    replaced_by_id  BIGINT UNSIGNED NULL,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    device_info     VARCHAR(255)    NULL,

    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by_id) REFERENCES refresh_tokens(id) ON DELETE SET NULL,
    INDEX idx_refresh_tokens_user (user_id),
    INDEX idx_refresh_tokens_expiry (expires_at)
) ENGINE=InnoDB;

-- ============================================================================
-- 2. ORGANIZATIONS  (real tenancy boundary for access control & data ownership)
-- ============================================================================

CREATE TABLE organizations (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(150)    NOT NULL,
    slug        VARCHAR(150)    NOT NULL,
    owner_id    BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_organizations_slug UNIQUE (slug),
    CONSTRAINT fk_organizations_owner FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

-- Org-scoped role: a user's role differs per organization (ORG_ADMIN vs MEMBER)
CREATE TABLE organization_memberships (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    organization_id BIGINT UNSIGNED NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    org_role        ENUM('ORG_ADMIN', 'MEMBER') NOT NULL DEFAULT 'MEMBER',
    joined_at       DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_org_membership UNIQUE (organization_id, user_id),
    CONSTRAINT fk_org_membership_org FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT fk_org_membership_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_org_membership_user (user_id)
) ENGINE=InnoDB;

-- ============================================================================
-- 3. PROJECTS
-- ============================================================================

CREATE TABLE projects (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    organization_id BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(150)    NOT NULL,
    slug            VARCHAR(150)    NOT NULL,
    description     VARCHAR(1000)   NULL,
    created_by      BIGINT UNSIGNED NOT NULL,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_project_org_slug UNIQUE (organization_id, slug),
    CONSTRAINT fk_projects_org FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT fk_projects_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_projects_org (organization_id)
) ENGINE=InnoDB;

-- ============================================================================
-- 4. RETRY POLICIES  (must exist before queues/jobs reference it)
-- ============================================================================

CREATE TABLE retry_policies (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(100)    NOT NULL,
    strategy            ENUM('FIXED','LINEAR','EXPONENTIAL') NOT NULL DEFAULT 'EXPONENTIAL',
    base_delay_seconds  INT UNSIGNED    NOT NULL DEFAULT 5,
    max_delay_seconds   INT UNSIGNED    NOT NULL DEFAULT 3600,
    multiplier          DECIMAL(4,2)    NOT NULL DEFAULT 2.00,
    max_retries         INT UNSIGNED    NOT NULL DEFAULT 3,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB;

-- ============================================================================
-- 5. QUEUES
-- ============================================================================

CREATE TABLE queues (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    project_id          BIGINT UNSIGNED NOT NULL,
    name                VARCHAR(150)    NOT NULL,
    description         VARCHAR(500)    NULL,

    max_concurrency     INT UNSIGNED    NOT NULL DEFAULT 5,
    rate_limit_per_sec  INT UNSIGNED    NULL,               -- NULL = unlimited

    default_retry_policy_id BIGINT UNSIGNED NULL,

    priority            SMALLINT        NOT NULL DEFAULT 0, -- higher = served first
    is_paused           BOOLEAN         NOT NULL DEFAULT FALSE,
    is_enabled          BOOLEAN         NOT NULL DEFAULT TRUE,

    version             INT             NOT NULL DEFAULT 0, -- optimistic lock for config edits

    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_queue_project_name UNIQUE (project_id, name),
    CONSTRAINT fk_queues_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE,
    CONSTRAINT fk_queues_retry_policy FOREIGN KEY (default_retry_policy_id) REFERENCES retry_policies(id) ON DELETE SET NULL,
    INDEX idx_queues_project (project_id)
) ENGINE=InnoDB;

-- ============================================================================
-- 6. WORKERS  (must exist before jobs.claimed_by_worker_id references it)
-- ============================================================================

CREATE TABLE workers (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    worker_name     VARCHAR(150)    NOT NULL,       -- e.g. hostname-pid
    queue_id        BIGINT UNSIGNED NULL,            -- NULL = polls all queues in project
    project_id      BIGINT UNSIGNED NOT NULL,
    status          ENUM('IDLE','BUSY','DRAINING','OFFLINE') NOT NULL DEFAULT 'IDLE',
    concurrency     INT UNSIGNED    NOT NULL DEFAULT 4,
    started_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    stopped_at      DATETIME(3)     NULL,

    CONSTRAINT fk_workers_queue FOREIGN KEY (queue_id) REFERENCES queues(id) ON DELETE SET NULL,
    CONSTRAINT fk_workers_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE,
    INDEX idx_workers_project_status (project_id, status)
) ENGINE=InnoDB;

-- ============================================================================
-- 7. JOBS  (the hot path — indexes tuned for the atomic claim query)
-- ============================================================================

CREATE TABLE jobs (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    queue_id            BIGINT UNSIGNED NOT NULL,

    job_type            VARCHAR(150)    NOT NULL,     -- maps to a registered handler
    payload             JSON            NOT NULL,
    metadata            JSON            NULL,

    idempotency_key     VARCHAR(255)    NULL,

    priority            SMALLINT        NOT NULL DEFAULT 0,
    status              ENUM('QUEUED','SCHEDULED','CLAIMED','RUNNING',
                              'COMPLETED','FAILED','RETRY','DEAD_LETTER','CANCELLED')
                                         NOT NULL DEFAULT 'QUEUED',

    job_kind            ENUM('IMMEDIATE','DELAYED','SCHEDULED','RECURRING','BATCH')
                                         NOT NULL DEFAULT 'IMMEDIATE',

    next_run_at         DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),  -- eligibility time
    timeout_seconds     INT UNSIGNED    NOT NULL DEFAULT 300,

    retry_policy_id     BIGINT UNSIGNED NULL,          -- overrides queue default if set
    max_retries         INT UNSIGNED    NOT NULL DEFAULT 3,
    retry_count         INT UNSIGNED    NOT NULL DEFAULT 0,

    batch_id            BIGINT UNSIGNED NULL,          -- groups jobs submitted together

    -- Workflow dependencies (bonus feature): this job will not be claimable
    -- until the referenced job reaches COMPLETED. NULL = no dependency, runs
    -- as normal. Enforced in the claim query (see JobClaimRepository), not
    -- as a DB trigger/constraint — keeping the rule in application code
    -- where it's testable and where the "what does completed mean" logic
    -- already lives (JobStateMachine).
    depends_on_job_id   BIGINT UNSIGNED NULL,

    claimed_by_worker_id BIGINT UNSIGNED NULL,
    claimed_at          DATETIME(3)     NULL,

    started_at          DATETIME(3)     NULL,
    completed_at        DATETIME(3)     NULL,

    version             INT             NOT NULL DEFAULT 0,  -- optimistic lock, secondary safety net

    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT uq_job_idempotency UNIQUE (queue_id, idempotency_key),
    CONSTRAINT fk_jobs_queue FOREIGN KEY (queue_id) REFERENCES queues(id) ON DELETE CASCADE,
    CONSTRAINT fk_jobs_retry_policy FOREIGN KEY (retry_policy_id) REFERENCES retry_policies(id) ON DELETE SET NULL,
    CONSTRAINT fk_jobs_claimed_worker FOREIGN KEY (claimed_by_worker_id) REFERENCES workers(id) ON DELETE SET NULL,
    -- Self-referencing FK for workflow dependencies. ON DELETE SET NULL:
    -- if the upstream job is deleted (e.g. its whole queue is deleted),
    -- the dependent job should become runnable rather than permanently
    -- stuck waiting on a dependency that can never complete.
    CONSTRAINT fk_jobs_depends_on FOREIGN KEY (depends_on_job_id) REFERENCES jobs(id) ON DELETE SET NULL,

    -- THE critical index: "next N claimable jobs in this queue, priority order"
    INDEX idx_jobs_claim (queue_id, status, priority DESC, next_run_at),
    -- reaper's cross-queue scan: "find stale RUNNING jobs"
    INDEX idx_jobs_status_updated (status, updated_at),
    INDEX idx_jobs_batch (batch_id),
    -- supports the claim query's dependency-completion lookup
    INDEX idx_jobs_depends_on (depends_on_job_id)
) ENGINE=InnoDB;

-- ============================================================================
-- 8. JOB STATE TRANSITIONS  (append-only audit trail)
-- ============================================================================

CREATE TABLE job_state_transitions (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    job_id          BIGINT UNSIGNED NOT NULL,
    from_status     VARCHAR(20)     NULL,     -- NULL on the initial transition
    to_status       VARCHAR(20)     NOT NULL,
    reason          VARCHAR(500)    NULL,
    worker_id       BIGINT UNSIGNED NULL,
    transitioned_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    CONSTRAINT fk_transitions_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_transitions_worker FOREIGN KEY (worker_id) REFERENCES workers(id) ON DELETE SET NULL,
    INDEX idx_transitions_job (job_id, transitioned_at)
) ENGINE=InnoDB;

-- ============================================================================
-- 9. RETRY HISTORY  (append-only)
-- ============================================================================

CREATE TABLE retry_history (
    id                      BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    job_id                  BIGINT UNSIGNED NOT NULL,
    attempt_number          INT UNSIGNED    NOT NULL,
    failure_reason          VARCHAR(1000)   NULL,
    delay_applied_seconds   INT UNSIGNED    NOT NULL,
    retried_at              DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    CONSTRAINT fk_retry_history_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT uq_retry_attempt UNIQUE (job_id, attempt_number),
    INDEX idx_retry_history_job (job_id)
) ENGINE=InnoDB;

-- ============================================================================
-- 10. WORKER HEARTBEATS
-- ============================================================================

CREATE TABLE worker_heartbeats (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    worker_id       BIGINT UNSIGNED NOT NULL,
    job_id          BIGINT UNSIGNED NULL,      -- job being executed at time of beat, if any
    heartbeat_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    cpu_load        DECIMAL(5,2)    NULL,
    memory_mb       INT UNSIGNED    NULL,

    CONSTRAINT fk_heartbeats_worker FOREIGN KEY (worker_id) REFERENCES workers(id) ON DELETE CASCADE,
    CONSTRAINT fk_heartbeats_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE SET NULL,
    -- reaper needs "latest heartbeat per worker" fast
    INDEX idx_heartbeats_worker_time (worker_id, heartbeat_at DESC)
) ENGINE=InnoDB;

-- ============================================================================
-- 11. EXECUTION LOGS
-- ============================================================================

CREATE TABLE execution_logs (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    job_id              BIGINT UNSIGNED NOT NULL,
    worker_id           BIGINT UNSIGNED NULL,
    attempt_number      INT UNSIGNED    NOT NULL DEFAULT 1,
    status              ENUM('SUCCESS','FAILURE','TIMEOUT') NOT NULL,
    started_at          DATETIME(3)     NOT NULL,
    finished_at         DATETIME(3)     NOT NULL,
    duration_ms         INT UNSIGNED    NOT NULL,
    error_message       VARCHAR(2000)   NULL,
    stack_trace         MEDIUMTEXT      NULL,
    cpu_time_ms         INT UNSIGNED    NULL,
    memory_used_mb      INT UNSIGNED    NULL,

    CONSTRAINT fk_exec_logs_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_exec_logs_worker FOREIGN KEY (worker_id) REFERENCES workers(id) ON DELETE SET NULL,
    INDEX idx_exec_logs_job (job_id, started_at DESC)
) ENGINE=InnoDB;

-- ============================================================================
-- 12. SCHEDULED JOBS  (delayed / cron sources that materialize into `jobs`)
-- ============================================================================

CREATE TABLE scheduled_jobs (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    queue_id            BIGINT UNSIGNED NOT NULL,
    job_type            VARCHAR(150)    NOT NULL,
    payload_template    JSON            NOT NULL,
    cron_expression     VARCHAR(100)    NULL,       -- NULL for one-off delayed/scheduled
    next_fire_at        DATETIME(3)     NOT NULL,
    is_recurring        BOOLEAN         NOT NULL DEFAULT FALSE,
    is_enabled          BOOLEAN         NOT NULL DEFAULT TRUE,
    last_fired_at       DATETIME(3)     NULL,
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    CONSTRAINT fk_scheduled_jobs_queue FOREIGN KEY (queue_id) REFERENCES queues(id) ON DELETE CASCADE,
    -- dispatcher's core scan: "what's due right now"
    INDEX idx_scheduled_jobs_due (is_enabled, next_fire_at)
) ENGINE=InnoDB;

-- ============================================================================
-- 13. DEAD LETTER QUEUE
-- ============================================================================

CREATE TABLE dead_letter_queue (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    job_id          BIGINT UNSIGNED NOT NULL,
    queue_id        BIGINT UNSIGNED NOT NULL,
    final_error     VARCHAR(2000)   NULL,
    total_attempts  INT UNSIGNED    NOT NULL,
    moved_at        DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    resolved        BOOLEAN         NOT NULL DEFAULT FALSE,
    resolved_action ENUM('RETRIED','DELETED') NULL,
    resolved_at     DATETIME(3)     NULL,

    CONSTRAINT uq_dlq_job UNIQUE (job_id),
    CONSTRAINT fk_dlq_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE,
    CONSTRAINT fk_dlq_queue FOREIGN KEY (queue_id) REFERENCES queues(id) ON DELETE CASCADE,
    INDEX idx_dlq_queue_resolved (queue_id, resolved)
) ENGINE=InnoDB;

-- ============================================================================
-- 14. METRICS  (pre-aggregated rollups; raw events come from execution_logs)
-- ============================================================================

CREATE TABLE metrics (
    id                      BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    queue_id                BIGINT UNSIGNED NOT NULL,
    bucket_start            DATETIME(3)     NOT NULL,   -- e.g. 1-minute rollup buckets
    jobs_completed          INT UNSIGNED    NOT NULL DEFAULT 0,
    jobs_failed             INT UNSIGNED    NOT NULL DEFAULT 0,
    jobs_retried            INT UNSIGNED    NOT NULL DEFAULT 0,
    avg_duration_ms         INT UNSIGNED    NULL,
    avg_queue_latency_ms    INT UNSIGNED    NULL,

    CONSTRAINT uq_metrics_queue_bucket UNIQUE (queue_id, bucket_start),
    CONSTRAINT fk_metrics_queue FOREIGN KEY (queue_id) REFERENCES queues(id) ON DELETE CASCADE,
    INDEX idx_metrics_queue_time (queue_id, bucket_start DESC)
) ENGINE=InnoDB;

-- ============================================================================
-- SEED DATA — base roles
-- ============================================================================

INSERT INTO roles (name) VALUES ('ADMIN'), ('USER');

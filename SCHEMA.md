# SCHEMA.md — PostgreSQL Database Schema & Flyway Migrations

> **Load this file when:** writing Flyway scripts, JPA entities, or any SQL queries.
> Tables are listed in dependency order (no FK violations on create).

---

## FLYWAY MIGRATION FILES

Location: `talentflow-core/src/main/resources/db/migration/`

---

### V1__extensions.sql
```sql
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```

---

### V2__job_description.sql
```sql
CREATE TABLE job_description (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    title           VARCHAR(255) NOT NULL,
    description     TEXT         NOT NULL,
    keywords        TEXT[]       DEFAULT '{}',
    required_skills TEXT[]       DEFAULT '{}',
    experience_min  INT,
    status          VARCHAR(50)  NOT NULL DEFAULT 'ACTIVE',
    created_by      VARCHAR(255),
    created_date    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_date    TIMESTAMPTZ,
    version         INT          NOT NULL DEFAULT 0,
    deleted_by      VARCHAR(255),
    delete_ts       TIMESTAMPTZ
);
CREATE INDEX idx_jd_status ON job_description(status) WHERE delete_ts IS NULL;
```

---

### V3__candidate.sql
```sql
CREATE TABLE candidate (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    job_id          UUID         NOT NULL REFERENCES job_description(id),
    full_name       VARCHAR(255) NOT NULL,
    email           VARCHAR(255),
    phone           VARCHAR(50),
    linkedin_url    VARCHAR(500),
    github_url      VARCHAR(500),
    current_role    VARCHAR(255),
    years_exp       INT,
    skills          TEXT[]       DEFAULT '{}',
    source_platform VARCHAR(100),
    raw_profile     JSONB,
    match_score     DECIMAL(5,2),
    sourced_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         INT          NOT NULL DEFAULT 0
);
CREATE INDEX idx_candidate_job   ON candidate(job_id);
CREATE INDEX idx_candidate_score ON candidate(match_score DESC);
```

---

### V4__candidate_embedding.sql
```sql
CREATE TABLE candidate_embedding (
    id           UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    candidate_id UUID NOT NULL REFERENCES candidate(id) ON DELETE CASCADE,
    embedding    vector(1536)  NOT NULL,
    model_used   VARCHAR(100),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);
-- HNSW index for fast approximate nearest-neighbour search
CREATE INDEX idx_embedding_hnsw
    ON candidate_embedding
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
```

---

### V5__benchmark_profile.sql
```sql
CREATE TABLE benchmark_profile (
    id        UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    job_id    UUID         NOT NULL REFERENCES job_description(id),
    name      VARCHAR(255) NOT NULL,
    embedding vector(1536),
    skills    TEXT[]       DEFAULT '{}',
    notes     TEXT
);
CREATE INDEX idx_benchmark_job ON benchmark_profile(job_id);
```

---

### V6__shortlist.sql
```sql
CREATE TABLE shortlist (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    job_id           UUID          NOT NULL REFERENCES job_description(id),
    candidate_id     UUID          NOT NULL REFERENCES candidate(id),
    similarity_score DECIMAL(5,4),
    skills_score     DECIMAL(5,2),
    final_score      DECIMAL(5,2),
    rank_position    INT,
    shortlisted_at   TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    UNIQUE (job_id, candidate_id)
);
CREATE INDEX idx_shortlist_job ON shortlist(job_id);
```

---

### V7__interview_question.sql
```sql
CREATE TABLE interview_question (
    id            UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    job_id        UUID         NOT NULL REFERENCES job_description(id),
    question_text TEXT         NOT NULL,
    category      VARCHAR(100),
    order_index   INT          NOT NULL DEFAULT 0,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE
);
CREATE INDEX idx_question_job ON interview_question(job_id, order_index);
```

---

### V8__interview_schedule.sql
```sql
CREATE TABLE interview_schedule (
    id                UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    candidate_id      UUID         NOT NULL REFERENCES candidate(id),
    job_id            UUID         NOT NULL REFERENCES job_description(id),
    scheduled_at      TIMESTAMPTZ  NOT NULL,
    duration_mins     INT          NOT NULL DEFAULT 45,
    video_room_url    VARCHAR(500),
    video_room_id     VARCHAR(255),
    calendar_event_id VARCHAR(255),
    email_sent        BOOLEAN      NOT NULL DEFAULT FALSE,
    status            VARCHAR(50)  NOT NULL DEFAULT 'SCHEDULED',
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_schedule_candidate ON interview_schedule(candidate_id);
CREATE INDEX idx_schedule_time      ON interview_schedule(scheduled_at)
    WHERE status = 'SCHEDULED';
```

---

### V9__interview_session.sql
```sql
CREATE TABLE interview_session (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    schedule_id     UUID         NOT NULL REFERENCES interview_schedule(id),
    candidate_id    UUID         NOT NULL REFERENCES candidate(id),
    started_at      TIMESTAMPTZ,
    ended_at        TIMESTAMPTZ,
    recording_url   VARCHAR(500),
    full_transcript TEXT,
    session_status  VARCHAR(50)  NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_session_candidate ON interview_session(candidate_id);
CREATE INDEX idx_session_schedule  ON interview_session(schedule_id);
```

---

### V10__interview_answer.sql
```sql
CREATE TABLE interview_answer (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id       UUID         NOT NULL REFERENCES interview_session(id),
    question_id      UUID         NOT NULL REFERENCES interview_question(id),
    answer_text      TEXT,
    answer_audio_url VARCHAR(500),
    recorded_at      TIMESTAMPTZ
);
CREATE INDEX idx_answer_session ON interview_answer(session_id);
```

---

### V11__feedback_report.sql
```sql
CREATE TABLE feedback_report (
    id                   UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id           UUID          NOT NULL REFERENCES interview_session(id),
    candidate_id         UUID          NOT NULL REFERENCES candidate(id),
    communication_score  DECIMAL(5,2),
    accuracy_score       DECIMAL(5,2),
    confidence_score     DECIMAL(5,2),
    team_player_score    DECIMAL(5,2),
    overall_score        DECIMAL(5,2),
    ai_summary           TEXT,
    strengths            TEXT[]        DEFAULT '{}',
    improvements         TEXT[]        DEFAULT '{}',
    recommendation       VARCHAR(50),
    recommendation_notes TEXT,
    pdf_report_path      VARCHAR(500),
    generated_at         TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_feedback_candidate ON feedback_report(candidate_id);
```

---

### V12__pipeline_run.sql
```sql
CREATE TABLE pipeline_run (
    id             UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    job_id         UUID         NOT NULL REFERENCES job_description(id),
    current_stage  VARCHAR(100) NOT NULL,
    stage_status   VARCHAR(50)  NOT NULL,
    started_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    completed_at   TIMESTAMPTZ,
    error_message  TEXT,
    metadata       JSONB
);
CREATE INDEX idx_pipeline_job ON pipeline_run(job_id);
```

---

### V13__agent_audit_log.sql
```sql
CREATE TABLE agent_audit_log (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    agent_name  VARCHAR(100) NOT NULL,
    action      VARCHAR(255) NOT NULL,
    entity_type VARCHAR(100),
    entity_id   UUID,
    payload     JSONB,
    result      JSONB,
    duration_ms BIGINT,
    logged_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_agent  ON agent_audit_log(agent_name, logged_at DESC);
CREATE INDEX idx_audit_entity ON agent_audit_log(entity_type, entity_id);
```

---

### V14__quartz_tables.sql
```sql
-- Quartz JDBC job store tables (PostgreSQL DDL)
-- Full DDL: https://github.com/quartz-scheduler/quartz/blob/main/quartz/src/main/resources/org/quartz/impl/jdbcjobstore/tables_postgres.sql
-- Copy the official Quartz PostgreSQL DDL here verbatim
```

---

## TABLE SUMMARY

| Table | Key FKs | Purpose |
|-------|---------|---------|
| `job_description` | — | JD + keywords + status |
| `candidate` | job_id | 20 sourced per JD |
| `candidate_embedding` | candidate_id | pgvector 1536-dim |
| `benchmark_profile` | job_id | 3 reference profiles |
| `shortlist` | job_id, candidate_id | top 5 ranked |
| `interview_question` | job_id | question bank |
| `interview_schedule` | candidate_id, job_id | video + calendar |
| `interview_session` | schedule_id, candidate_id | live session record |
| `interview_answer` | session_id, question_id | per-question answers |
| `feedback_report` | session_id, candidate_id | AI scores + summary |
| `pipeline_run` | job_id | stage state machine |
| `agent_audit_log` | — | every agent action |

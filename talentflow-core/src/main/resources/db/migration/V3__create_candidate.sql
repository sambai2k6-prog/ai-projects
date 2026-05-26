-- V3: Create candidate table
-- Stores candidates sourced from LinkedIn, GitHub, and other platforms.
-- raw_profile holds the original platform-specific JSON payload.

CREATE TABLE candidate (
    id              UUID           NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    version         INTEGER        NOT NULL DEFAULT 0,
    job_id          UUID           NOT NULL REFERENCES job_description (id),
    full_name       VARCHAR(512)   NOT NULL,
    email           VARCHAR(255),
    phone           VARCHAR(50),
    linkedin_url    VARCHAR(500),
    github_url      VARCHAR(500),
    current_position VARCHAR(512),
    years_exp       INTEGER,
    skills          TEXT[],
    source_platform VARCHAR(255),
    match_score     NUMERIC(5, 2),
    raw_profile     JSONB,
    sourced_at      TIMESTAMPTZ
);

CREATE INDEX idx_candidate_job_id ON candidate (job_id);
CREATE INDEX idx_candidate_match_score ON candidate (job_id, match_score DESC);
CREATE INDEX idx_candidate_email ON candidate (email);
CREATE INDEX idx_candidate_raw_profile ON candidate USING gin (raw_profile);

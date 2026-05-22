-- V2: Create job_description table
-- Stores job postings that drive the entire recruitment pipeline.
-- Soft-delete is supported via deleted_by and delete_ts columns.

CREATE TABLE job_description (
    id                UUID         NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    version           INTEGER      NOT NULL DEFAULT 0,
    title             VARCHAR(512) NOT NULL,
    description       TEXT         NOT NULL,
    keywords          TEXT[],
    required_skills   TEXT[],
    experience_min    INTEGER,
    status            VARCHAR(50)  NOT NULL DEFAULT 'DRAFT',
    created_by        VARCHAR(255),
    created_date      TIMESTAMPTZ,
    last_modified_by  VARCHAR(255),
    last_modified_date TIMESTAMPTZ,
    deleted_by        VARCHAR(255),
    delete_ts         TIMESTAMPTZ
);

CREATE INDEX idx_job_description_status ON job_description (status);
CREATE INDEX idx_job_description_delete_ts ON job_description (delete_ts);

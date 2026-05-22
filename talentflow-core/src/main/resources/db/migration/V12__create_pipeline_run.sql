-- V12: Create pipeline_run table
-- Tracks the execution of the full recruitment pipeline for a given job.
-- job_id is stored as a plain UUID (not a FK) to allow pipeline runs
-- to be created before or after job_description records are soft-deleted.
-- current_stage values match PipelineStage enum:
--   SOURCING, SHORTLISTING, SCHEDULING, INTERVIEWING, FEEDBACK, COMPLETE
-- stage_status values: RUNNING, COMPLETED, FAILED, SKIPPED

CREATE TABLE pipeline_run (
    id            UUID        NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    started_at    TIMESTAMPTZ,
    job_id        UUID        NOT NULL,
    current_stage VARCHAR(100) NOT NULL,
    stage_status  VARCHAR(100) NOT NULL,
    completed_at  TIMESTAMPTZ,
    error_message TEXT,
    metadata      JSONB
);

CREATE INDEX idx_pipeline_run_job_id ON pipeline_run (job_id);
CREATE INDEX idx_pipeline_run_job_started ON pipeline_run (job_id, started_at DESC);
CREATE INDEX idx_pipeline_run_stage ON pipeline_run (current_stage, stage_status);
CREATE INDEX idx_pipeline_run_metadata ON pipeline_run USING gin (metadata);

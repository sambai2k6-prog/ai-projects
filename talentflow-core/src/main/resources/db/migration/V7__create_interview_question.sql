-- V7: Create interview_question table
-- Stores the question bank associated with each job description.
-- The interview agent selects active questions ordered by order_index.
-- category values: 'TECHNICAL', 'BEHAVIORAL', 'TEAM_COLLABORATION', 'SITUATIONAL'

CREATE TABLE interview_question (
    id            UUID        NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    job_id        UUID        REFERENCES job_description (id) ON DELETE CASCADE,
    question_text TEXT        NOT NULL,
    category      VARCHAR(255),
    order_index   INTEGER     NOT NULL DEFAULT 0,
    is_active     BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_interview_question_job_id ON interview_question (job_id);
CREATE INDEX idx_interview_question_job_active ON interview_question (job_id, is_active, order_index);

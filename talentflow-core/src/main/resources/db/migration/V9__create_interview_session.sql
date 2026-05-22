-- V9: Create interview_session table
-- Tracks the live interview session: start/end times, transcript, and recording.
-- full_transcript is the complete text transcript of the voice interview.
-- session_status transitions: PENDING -> IN_PROGRESS -> COMPLETED | FAILED

CREATE TABLE interview_session (
    id             UUID        NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    created_at     TIMESTAMPTZ,
    schedule_id    UUID        REFERENCES interview_schedule (id),
    candidate_id   UUID        REFERENCES candidate (id),
    started_at     TIMESTAMPTZ,
    ended_at       TIMESTAMPTZ,
    recording_url  VARCHAR(500),
    full_transcript TEXT,
    session_status VARCHAR(50) NOT NULL
);

CREATE UNIQUE INDEX idx_interview_session_schedule ON interview_session (schedule_id);
CREATE INDEX idx_interview_session_candidate ON interview_session (candidate_id);
CREATE INDEX idx_interview_session_status ON interview_session (session_status);

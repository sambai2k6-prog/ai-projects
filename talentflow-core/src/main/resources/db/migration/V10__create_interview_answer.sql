-- V10: Create interview_answer table
-- Stores individual answers captured during an interview session.
-- Each row links a session answer to the specific question that was asked.
-- answer_audio_url points to object storage for the raw audio file.

CREATE TABLE interview_answer (
    id               UUID        NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    session_id       UUID        REFERENCES interview_session (id) ON DELETE CASCADE,
    question_id      UUID        REFERENCES interview_question (id),
    answer_text      TEXT,
    answer_audio_url VARCHAR(500),
    recorded_at      TIMESTAMPTZ
);

CREATE INDEX idx_interview_answer_session ON interview_answer (session_id);
CREATE INDEX idx_interview_answer_session_recorded ON interview_answer (session_id, recorded_at ASC);

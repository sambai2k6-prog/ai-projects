-- V11: Create feedback_report table
-- Stores AI-generated feedback reports produced after each completed interview session.
-- Scores are on a 0-100 scale (precision 5, scale 2).
-- recommendation values match the Recommendation enum:
--   STRONGLY_RECOMMEND, RECOMMEND, CONDITIONAL, DO_NOT_RECOMMEND

CREATE TABLE feedback_report (
    id                   UUID         NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    generated_at         TIMESTAMPTZ,
    session_id           UUID         UNIQUE REFERENCES interview_session (id),
    candidate_id         UUID         REFERENCES candidate (id),
    communication_score  NUMERIC(5, 2),
    accuracy_score       NUMERIC(5, 2),
    confidence_score     NUMERIC(5, 2),
    team_player_score    NUMERIC(5, 2),
    overall_score        NUMERIC(5, 2),
    ai_summary           TEXT,
    strengths            TEXT[],
    improvements         TEXT[],
    recommendation       VARCHAR(50),
    recommendation_notes TEXT,
    pdf_report_path      VARCHAR(500)
);

CREATE INDEX idx_feedback_report_candidate ON feedback_report (candidate_id);
CREATE INDEX idx_feedback_report_session ON feedback_report (session_id);
CREATE INDEX idx_feedback_report_recommendation ON feedback_report (recommendation);

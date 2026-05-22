-- V8: Create interview_schedule table
-- Records scheduled interview slots created by the scheduling agent.
-- video_room_url / video_room_id are populated by the video conferencing integration.
-- calendar_event_id is the Google Calendar event ID for the invite.

CREATE TABLE interview_schedule (
    id               UUID        NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    created_at       TIMESTAMPTZ,
    candidate_id     UUID        REFERENCES candidate (id),
    job_id           UUID        REFERENCES job_description (id),
    scheduled_at     TIMESTAMPTZ NOT NULL,
    duration_mins    INTEGER     DEFAULT 45,
    video_room_url   VARCHAR(500),
    video_room_id    VARCHAR(255),
    calendar_event_id VARCHAR(255),
    email_sent       BOOLEAN     DEFAULT FALSE,
    status           VARCHAR(50) NOT NULL
);

CREATE INDEX idx_interview_schedule_candidate ON interview_schedule (candidate_id);
CREATE INDEX idx_interview_schedule_job ON interview_schedule (job_id);
CREATE INDEX idx_interview_schedule_status ON interview_schedule (status, scheduled_at);

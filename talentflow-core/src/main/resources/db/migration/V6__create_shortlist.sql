-- V6: Create shortlist table
-- Records the output of the shortlisting agent: scored and ranked candidates per job.
-- similarity_score = cosine similarity vs benchmark embedding (0-1)
-- skills_score = keyword overlap score (0-100)
-- final_score = weighted combination of similarity and skills scores (0-100)

CREATE TABLE shortlist (
    id               UUID          NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    shortlisted_at   TIMESTAMPTZ,
    job_id           UUID          REFERENCES job_description (id),
    candidate_id     UUID          REFERENCES candidate (id),
    similarity_score NUMERIC(5, 4),
    skills_score     NUMERIC(5, 2),
    final_score      NUMERIC(5, 2),
    rank_position    INTEGER
);

CREATE UNIQUE INDEX idx_shortlist_job_candidate ON shortlist (job_id, candidate_id);
CREATE INDEX idx_shortlist_job_rank ON shortlist (job_id, rank_position ASC);
CREATE INDEX idx_shortlist_job_final_score ON shortlist (job_id, final_score DESC);

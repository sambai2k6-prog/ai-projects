-- V5: Create benchmark_profile table
-- Stores ideal-candidate benchmark embeddings used by the shortlisting agent.
-- Multiple benchmarks can be created per job description for multi-faceted scoring.

CREATE TABLE benchmark_profile (
    id           UUID         NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    job_id       UUID         REFERENCES job_description (id) ON DELETE CASCADE,
    name         VARCHAR(512) NOT NULL,
    embedding    vector(1536),
    skills       TEXT[],
    notes        TEXT
);

CREATE INDEX idx_benchmark_profile_job_id ON benchmark_profile (job_id);

-- IVFFlat index for approximate nearest-neighbour search
CREATE INDEX idx_benchmark_embedding_ivfflat
    ON benchmark_profile USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 10);

-- V4: Create candidate_embedding table
-- Stores 1536-dimension vector embeddings for semantic similarity search.
-- One embedding per candidate; vector dimension matches text-embedding-3-small output.

CREATE TABLE candidate_embedding (
    id           UUID         NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    created_at   TIMESTAMPTZ,
    candidate_id UUID         REFERENCES candidate (id) ON DELETE CASCADE,
    embedding    vector(1536),
    model_used   VARCHAR(255)
);

CREATE UNIQUE INDEX idx_candidate_embedding_candidate_id ON candidate_embedding (candidate_id);

-- IVFFlat index for approximate nearest-neighbour search (cosine distance)
-- Set lists = sqrt(expected row count); tune after data load
CREATE INDEX idx_candidate_embedding_ivfflat
    ON candidate_embedding USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

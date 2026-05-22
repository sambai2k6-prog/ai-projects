-- V1: Enable required PostgreSQL extensions
-- pgvector for semantic similarity search on candidate and benchmark embeddings
-- uuid-ossp for UUID generation (used as primary keys across all entities)

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "vector";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- TalentFlow AI — PostgreSQL initialisation script
-- Runs once when the container is first created.

-- Enable pgvector extension for semantic candidate search
CREATE EXTENSION IF NOT EXISTS vector;

-- Enable UUID generation support
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Enable pg_trgm for text similarity search
CREATE EXTENSION IF NOT EXISTS pg_trgm;

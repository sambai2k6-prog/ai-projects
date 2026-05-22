-- V13: Create agent_audit_log table
-- Records every agent action for auditing, debugging, and performance monitoring.
-- payload stores the input arguments to the agent method.
-- result stores the output or error details from the agent method.
-- duration_ms is the wall-clock execution time in milliseconds.

CREATE TABLE agent_audit_log (
    id          UUID         NOT NULL DEFAULT uuid_generate_v4() PRIMARY KEY,
    logged_at   TIMESTAMPTZ,
    agent_name  VARCHAR(255) NOT NULL,
    action      VARCHAR(255) NOT NULL,
    entity_type VARCHAR(255),
    entity_id   UUID,
    payload     JSONB,
    result      JSONB,
    duration_ms BIGINT
);

CREATE INDEX idx_agent_audit_log_agent ON agent_audit_log (agent_name, logged_at DESC);
CREATE INDEX idx_agent_audit_log_entity ON agent_audit_log (entity_id);
CREATE INDEX idx_agent_audit_log_action ON agent_audit_log (action);
CREATE INDEX idx_agent_audit_payload ON agent_audit_log USING gin (payload);
CREATE INDEX idx_agent_audit_result ON agent_audit_log USING gin (result);

package com.talentflow.core.entity;

import com.talentflow.core.converter.JsonbConverter;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@JmixEntity(name = "tf_AgentAuditLog")
@Entity
@Table(name = "agent_audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AgentAuditLog {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "logged_at")
    private Instant loggedAt;

    @Column(name = "agent_name", nullable = false, length = 255)
    private String agentName;

    @Column(name = "action", nullable = false, length = 255)
    private String action;

    @Column(name = "entity_type", length = 255)
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Convert(converter = JsonbConverter.class)
    @Column(name = "payload", columnDefinition = "jsonb")
    private Map<String, Object> payload = new HashMap<>();

    @Convert(converter = JsonbConverter.class)
    @Column(name = "result", columnDefinition = "jsonb")
    private Map<String, Object> result = new HashMap<>();

    @Column(name = "duration_ms")
    private Long durationMs;
}

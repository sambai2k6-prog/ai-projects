package com.talentflow.core.repository;

import com.talentflow.core.entity.AgentAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AgentAuditLogRepository extends JpaRepository<AgentAuditLog, UUID> {

    List<AgentAuditLog> findByAgentNameOrderByLoggedAtDesc(String agentName);

    List<AgentAuditLog> findByEntityId(UUID entityId);
}

package com.talentflow.orchestrator.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentflow.core.entity.AgentAuditLog;
import com.talentflow.core.repository.AgentAuditLogRepository;
import com.talentflow.core.annotation.AgentAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class AgentAuditAspect {

    private final AgentAuditLogRepository auditRepo;
    private final ObjectMapper objectMapper;

    @Around("@annotation(agentAction)")
    public Object auditAgentAction(ProceedingJoinPoint pjp, AgentAction agentAction) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        Exception error = null;

        try {
            result = pjp.proceed();
            return result;
        } catch (Exception e) {
            error = e;
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - start;
            writeAuditLog(agentAction, pjp, result, error, duration);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void writeAuditLog(AgentAction action, ProceedingJoinPoint pjp,
                                  Object result, Exception error, long duration) {
        try {
            AgentAuditLog auditLog = new AgentAuditLog();
            auditLog.setLoggedAt(Instant.now());
            auditLog.setAgentName(action.agent());
            auditLog.setAction(action.value());
            auditLog.setDurationMs(duration);

            // Extract first UUID argument as entity ID if present
            for (Object arg : pjp.getArgs()) {
                if (arg instanceof UUID id) {
                    auditLog.setEntityId(id);
                    break;
                }
            }

            if (error != null) {
                auditLog.setResult(Map.of(
                        "status", "ERROR",
                        "error", error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName()
                ));
            } else {
                auditLog.setResult(Map.of("status", "SUCCESS"));
            }

            auditRepo.save(auditLog);
        } catch (Exception ex) {
            // Never let audit failure propagate and break the main flow
            log.warn("[AgentAuditAspect] Failed to write audit log for agent={} action={}: {}",
                    action.agent(), action.value(), ex.getMessage());
        }
    }
}

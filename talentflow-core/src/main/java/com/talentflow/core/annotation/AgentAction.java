package com.talentflow.core.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an agent action for audit logging and observability.
 * Methods annotated with @AgentAction will be intercepted to record execution
 * details into the AgentAuditLog table.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AgentAction {

    /**
     * A concise description of the action being performed.
     * Examples: "SOURCE_CANDIDATES", "SCORE_CANDIDATE", "SCHEDULE_INTERVIEW"
     */
    String value();

    /**
     * The logical name of the agent that owns this action.
     * Examples: "SourcingAgent", "ShortlistingAgent", "EmailAgent"
     */
    String agent();
}

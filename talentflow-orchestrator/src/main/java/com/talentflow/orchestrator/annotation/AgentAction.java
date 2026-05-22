package com.talentflow.orchestrator.annotation;

/**
 * @deprecated Use {@link com.talentflow.core.annotation.AgentAction} instead.
 * The canonical {@code @AgentAction} annotation lives in {@code talentflow-core}
 * and is intercepted by {@link com.talentflow.orchestrator.aspect.AgentAuditAspect}.
 */
@Deprecated(forRemoval = true)
public final class AgentAction {
    private AgentAction() {}
}

package com.talentflow.orchestrator.bpm;

import com.talentflow.agent.feedback.FeedbackAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("feedbackAgentDelegate")
@RequiredArgsConstructor
@Slf4j
public class FeedbackAgentDelegate implements JavaDelegate {

    private final FeedbackAgent feedbackAgent;

    @Override
    public void execute(DelegateExecution execution) {
        String sessionIdStr = (String) execution.getVariable("sessionId");
        UUID sessionId = UUID.fromString(sessionIdStr);
        log.info("[FeedbackAgentDelegate] Generating feedback for session {}", sessionId);
        feedbackAgent.generateFeedback(sessionId);
    }
}

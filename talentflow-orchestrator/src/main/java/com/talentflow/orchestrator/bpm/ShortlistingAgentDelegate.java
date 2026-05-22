package com.talentflow.orchestrator.bpm;

import com.talentflow.agent.shortlist.ShortlistingAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("shortlistingAgentDelegate")
@RequiredArgsConstructor
@Slf4j
public class ShortlistingAgentDelegate implements JavaDelegate {

    private final ShortlistingAgent shortlistingAgent;

    @Override
    public void execute(DelegateExecution execution) {
        String jobIdStr = (String) execution.getVariable("jobId");
        UUID jobId = UUID.fromString(jobIdStr);
        log.info("[ShortlistingAgentDelegate] Shortlisting candidates for job {}", jobId);
        shortlistingAgent.shortlistCandidates(jobId);
    }
}

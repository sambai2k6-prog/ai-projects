package com.talentflow.orchestrator.bpm;

import com.talentflow.agent.email.EmailSchedulingAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component("emailSchedulingAgentDelegate")
@RequiredArgsConstructor
@Slf4j
public class EmailSchedulingAgentDelegate implements JavaDelegate {

    private final EmailSchedulingAgent emailAgent;

    @Override
    public void execute(DelegateExecution execution) {
        String jobIdStr = (String) execution.getVariable("jobId");
        UUID jobId = UUID.fromString(jobIdStr);

        @SuppressWarnings("unchecked")
        List<String> proposedTimesRaw = (List<String>) execution.getVariable("proposedInterviewTimes");
        List<Instant> proposedTimes = new ArrayList<>();
        if (proposedTimesRaw != null) {
            for (String ts : proposedTimesRaw) {
                proposedTimes.add(Instant.parse(ts));
            }
        }

        log.info("[EmailSchedulingAgentDelegate] Scheduling interviews for job {} with {} proposed times",
                jobId, proposedTimes.size());
        emailAgent.scheduleInterviews(jobId, proposedTimes);
    }
}

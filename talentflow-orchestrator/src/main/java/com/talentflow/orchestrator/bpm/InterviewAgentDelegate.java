package com.talentflow.orchestrator.bpm;

import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("interviewAgentDelegate")
@Slf4j
public class InterviewAgentDelegate implements JavaDelegate {

    @Override
    public void execute(DelegateExecution execution) {
        String jobIdStr = (String) execution.getVariable("jobId");
        UUID jobId = UUID.fromString(jobIdStr);
        log.info("[InterviewAgentDelegate] Interviews triggered by Quartz for job {}", jobId);
        // Interview sessions are triggered externally by Quartz scheduler
        // when the scheduled interview time arrives. This delegate logs the BPM transition.
    }
}

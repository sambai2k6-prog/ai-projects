package com.talentflow.orchestrator.bpm;

import com.talentflow.orchestrator.RecruitmentPipelineOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("sourcingAgentDelegate")
@RequiredArgsConstructor
@Slf4j
public class SourcingAgentDelegate implements JavaDelegate {

    private final RecruitmentPipelineOrchestrator orchestrator;

    @Override
    public void execute(DelegateExecution execution) {
        String jobIdStr = (String) execution.getVariable("jobId");
        UUID jobId = UUID.fromString(jobIdStr);
        log.info("[SourcingAgentDelegate] Starting pipeline for job {}", jobId);
        orchestrator.startPipeline(jobId);
    }
}

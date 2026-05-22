package com.talentflow.app.controller;

import com.talentflow.agent.email.EmailSchedulingAgent;
import com.talentflow.core.entity.PipelineRun;
import com.talentflow.core.repository.PipelineRunRepository;
import com.talentflow.orchestrator.RecruitmentPipelineOrchestrator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pipeline")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Pipeline", description = "Recruitment pipeline management endpoints")
public class PipelineController {

    private final RecruitmentPipelineOrchestrator orchestrator;
    private final PipelineRunRepository pipelineRunRepository;
    private final EmailSchedulingAgent emailSchedulingAgent;

    @PostMapping("/start/{jobId}")
    @Operation(
            summary = "Start recruitment pipeline",
            description = "Initiates the full AI-powered recruitment pipeline for the given job description ID."
    )
    public ResponseEntity<PipelineRun> startPipeline(
            @Parameter(description = "UUID of the job description") @PathVariable UUID jobId) {
        log.info("[PipelineController] Start pipeline request for job {}", jobId);
        PipelineRun run = orchestrator.startPipeline(jobId);
        return ResponseEntity.ok(run);
    }

    @GetMapping("/status/{jobId}")
    @Operation(
            summary = "Get pipeline status",
            description = "Returns the latest pipeline run status for the given job description ID."
    )
    public ResponseEntity<PipelineRun> getPipelineStatus(
            @Parameter(description = "UUID of the job description") @PathVariable UUID jobId) {
        return pipelineRunRepository.findTopByJobIdOrderByStartedAtDesc(jobId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/schedule-interviews/{jobId}")
    @Operation(
            summary = "Schedule interviews",
            description = "Schedules interviews for the top shortlisted candidates. "
                    + "Accepts a list of proposed interview times in ISO-8601 format."
    )
    public ResponseEntity<Void> scheduleInterviews(
            @Parameter(description = "UUID of the job description") @PathVariable UUID jobId,
            @RequestBody List<Instant> proposedTimes) {
        log.info("[PipelineController] Schedule interviews request for job {} with {} time slots",
                jobId, proposedTimes != null ? proposedTimes.size() : 0);
        emailSchedulingAgent.scheduleInterviews(jobId, proposedTimes);
        return ResponseEntity.ok().build();
    }
}

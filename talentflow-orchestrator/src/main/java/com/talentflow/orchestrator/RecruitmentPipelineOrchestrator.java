package com.talentflow.orchestrator;

import com.talentflow.agent.shortlist.ShortlistingAgent;
import com.talentflow.agent.sourcing.SourcingAgent;
import com.talentflow.core.event.CandidatesShortlistedException;
import com.talentflow.core.event.CandidatesSourcedException;
import com.talentflow.core.event.FeedbackReadyEvent;
import com.talentflow.core.event.InterviewCompletedException;
import com.talentflow.core.event.InterviewsScheduledException;
import com.talentflow.core.repository.FeedbackReportRepository;
import com.talentflow.core.repository.JobDescriptionRepository;
import com.talentflow.core.repository.PipelineRunRepository;
import com.talentflow.core.entity.PipelineRun;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class RecruitmentPipelineOrchestrator {

    private final SourcingAgent sourcingAgent;
    private final ShortlistingAgent shortlistingAgent;
    private final PipelineRunRepository pipelineRepo;
    private final JobDescriptionRepository jobDescRepo;
    private final FeedbackReportRepository feedbackReportRepository;
    private final SimpMessagingTemplate websocket;

    /**
     * Called from JMIX UI or REST API to kick off the full recruitment pipeline for a job.
     */
    @Transactional
    public PipelineRun startPipeline(UUID jobId) {
        PipelineRun run = new PipelineRun();
        run.setJobId(jobId);
        run.setCurrentStage("SOURCING");
        run.setStageStatus("IN_PROGRESS");
        run = pipelineRepo.save(run);
        final UUID runId = run.getId();

        broadcastStageEvent(jobId, "SOURCING", "IN_PROGRESS");
        log.info("[Orchestrator] Starting pipeline for job {} (run={})", jobId, runId);

        Thread.ofVirtual().start(() -> {
            try {
                sourcingAgent.sourceCandidates(jobId);
                updateStage(runId, "SOURCING", "COMPLETED");
            } catch (Exception e) {
                updateStage(runId, "SOURCING", "FAILED");
                log.error("[Orchestrator] Sourcing failed for job {}", jobId, e);
            }
        });

        return run;
    }

    @KafkaListener(topics = "talent.candidates.sourced", groupId = "orchestrator")
    public void onCandidatesSourced(CandidatesSourcedException event) {
        log.info("[Orchestrator] Candidates sourced for job {}: {} candidates", event.jobId(), event.count());
        updateStageByJobId(event.jobId(), "SHORTLISTING", "IN_PROGRESS");
        broadcastStageEvent(event.jobId(), "SHORTLISTING", "IN_PROGRESS");
        shortlistingAgent.shortlistCandidates(event.jobId());
    }

    @KafkaListener(topics = "talent.candidates.shortlisted", groupId = "orchestrator")
    public void onCandidatesShortlisted(CandidatesShortlistedException event) {
        log.info("[Orchestrator] Candidates shortlisted for job {}", event.jobId());
        updateStageByJobId(event.jobId(), "SCHEDULING", "WAITING_RECRUITER");
        broadcastStageEvent(event.jobId(), "SCHEDULING", "WAITING_RECRUITER");
    }

    @KafkaListener(topics = "talent.interviews.scheduled", groupId = "orchestrator")
    public void onInterviewsScheduled(InterviewsScheduledException event) {
        log.info("[Orchestrator] Interviews scheduled for job {}", event.jobId());
        updateStageByJobId(event.jobId(), "INTERVIEWING", "WAITING_SCHEDULED_TIME");
        broadcastStageEvent(event.jobId(), "INTERVIEWING", "WAITING_SCHEDULED_TIME");
    }

    @KafkaListener(topics = "talent.interview.completed", groupId = "orchestrator")
    public void onInterviewCompleted(InterviewCompletedException event) {
        log.info("[Orchestrator] Interview completed for candidate {} in job {}", event.candidateId(), event.jobId());
        updateStageByJobId(event.jobId(), "FEEDBACK", "IN_PROGRESS");
        broadcastStageEvent(event.jobId(), "FEEDBACK", "IN_PROGRESS");
    }

    @KafkaListener(topics = "talent.feedback.ready", groupId = "orchestrator")
    public void onFeedbackReady(FeedbackReadyEvent event) {
        log.info("[Orchestrator] Feedback ready for candidate {} in job {}", event.candidateId(), event.jobId());
        long completedCount = feedbackReportRepository.countBySession_Schedule_JobDescription_Id(event.jobId());
        if (completedCount >= 3) {
            updateStageByJobId(event.jobId(), "COMPLETE", "COMPLETED");
            broadcastStageEvent(event.jobId(), "COMPLETE", "COMPLETED");
            log.info("[Orchestrator] Pipeline COMPLETE for job {}", event.jobId());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void updateStage(UUID runId, String stage, String status) {
        pipelineRepo.findById(runId).ifPresent(run -> {
            run.setCurrentStage(stage);
            run.setStageStatus(status);
            if ("COMPLETED".equals(status) || "COMPLETE".equals(stage)) {
                run.setCompletedAt(Instant.now());
            }
            pipelineRepo.save(run);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void updateStageByJobId(UUID jobId, String stage, String status) {
        pipelineRepo.findTopByJobIdOrderByStartedAtDesc(jobId).ifPresent(run -> {
            run.setCurrentStage(stage);
            run.setStageStatus(status);
            if ("COMPLETED".equals(status) || "COMPLETE".equals(stage)) {
                run.setCompletedAt(Instant.now());
            }
            pipelineRepo.save(run);
        });
    }

    private void broadcastStageEvent(UUID jobId, String stage, String status) {
        try {
            PipelineStageEvent event = new PipelineStageEvent(stage, status, Instant.now());
            websocket.convertAndSend("/topic/pipeline/" + jobId, event);
        } catch (Exception e) {
            log.warn("[Orchestrator] Failed to broadcast WebSocket event for job {}: {}", jobId, e.getMessage());
        }
    }

    public record PipelineStageEvent(String stage, String status, Instant timestamp) {}
}

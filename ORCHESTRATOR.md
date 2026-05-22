# ORCHESTRATOR.md — Pipeline Orchestrator & BPM

> **Load this file when:** implementing the orchestrator, Kafka listeners,
> Flowable BPM delegate beans, or AOP audit aspect.
> Package: `com.talentflow.orchestrator`

---

## PIPELINE ORCHESTRATOR

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class RecruitmentPipelineOrchestrator {

    private final SourcingAgent sourcingAgent;
    private final ShortlistingAgent shortlistingAgent;
    private final PipelineRunRepository pipelineRepo;
    private final JobDescriptionRepository jobDescRepo;

    /** Called from JMIX UI or REST API to start pipeline for a job */
    @Transactional
    public PipelineRun startPipeline(UUID jobId) {
        PipelineRun run = new PipelineRun();
        run.setJobId(jobId);
        run.setCurrentStage("SOURCING");
        run.setStageStatus("IN_PROGRESS");
        run = pipelineRepo.save(run);
        final UUID runId = run.getId();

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
        updateStageByJobId(event.jobId(), "SHORTLISTING", "IN_PROGRESS");
        shortlistingAgent.shortlistCandidates(event.jobId());
    }

    @KafkaListener(topics = "talent.candidates.shortlisted", groupId = "orchestrator")
    public void onCandidatesShortlisted(CandidatesShortlistedException event) {
        updateStageByJobId(event.jobId(), "SCHEDULING", "WAITING_RECRUITER");
        // Recruiter must confirm interview times via JMIX UI → then call emailAgent
    }

    @KafkaListener(topics = "talent.interviews.scheduled", groupId = "orchestrator")
    public void onInterviewsScheduled(InterviewsScheduledException event) {
        updateStageByJobId(event.jobId(), "INTERVIEWING", "WAITING_SCHEDULED_TIME");
    }

    @KafkaListener(topics = "talent.feedback.ready", groupId = "orchestrator")
    public void onFeedbackReady(FeedbackReadyEvent event) {
        // Check if all 3 candidates have feedback → mark pipeline COMPLETE
        long completedCount = feedbackRepo.countByJobId(event.jobId());
        if (completedCount >= 3) {
            updateStageByJobId(event.jobId(), "COMPLETE", "COMPLETED");
            log.info("[Orchestrator] Pipeline COMPLETE for job {}", event.jobId());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    private void updateStage(UUID runId, String stage, String status) {
        pipelineRepo.findById(runId).ifPresent(run -> {
            run.setCurrentStage(stage);
            run.setStageStatus(status);
            if ("COMPLETED".equals(status)) run.setCompletedAt(Instant.now());
            pipelineRepo.save(run);
        });
    }
}
```

---

## FLOWABLE BPM DELEGATE BEANS

```java
// Each implements JavaDelegate for Flowable process tasks

@Component("sourcingAgentDelegate")
@RequiredArgsConstructor
public class SourcingAgentDelegate implements JavaDelegate {
    private final SourcingAgent sourcingAgent;
    @Override
    public void execute(DelegateExecution execution) {
        UUID jobId = UUID.fromString((String) execution.getVariable("jobId"));
        sourcingAgent.sourceCandidates(jobId);
    }
}

// Generate the same pattern for:
// shortlistingAgentDelegate → ShortlistingAgent.shortlistCandidates
// emailSchedulingAgentDelegate → EmailSchedulingAgent.scheduleInterviews
// feedbackAgentDelegate → FeedbackAgent.generateFeedback
```

---

## AOP AUDIT ASPECT

```java
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class AgentAuditAspect {

    private final AgentAuditLogRepository auditRepo;
    private final ObjectMapper objectMapper;

    @Around("@annotation(agentAction)")
    public Object auditAgentAction(ProceedingJoinPoint pjp,
                                    AgentAction agentAction) throws Throwable {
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
    private void writeAuditLog(AgentAction action, ProceedingJoinPoint pjp,
                                 Object result, Exception error, long duration) {
        try {
            AgentAuditLog log = new AgentAuditLog();
            log.setAgentName(action.agent());
            log.setAction(action.value());
            log.setDurationMs(duration);
            if (pjp.getArgs().length > 0 && pjp.getArgs()[0] instanceof UUID id) {
                log.setEntityId(id);
            }
            log.setResult(error != null
                ? Map.of("error", error.getMessage())
                : Map.of("status", "SUCCESS"));
            auditRepo.save(log);
        } catch (Exception ex) {
            // never let audit failure break the main flow
        }
    }
}
```

---

## FLOWABLE BPMN XML

File: `talentflow-app/src/main/resources/processes/recruitment-pipeline.bpmn20.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
             xmlns:flowable="http://flowable.org/bpmn"
             targetNamespace="com.talentflow">

  <process id="recruitmentPipeline" name="AI Recruitment Pipeline" isExecutable="true">

    <startEvent id="start"/>
    <sequenceFlow sourceRef="start" targetRef="sourcing"/>

    <serviceTask id="sourcing" name="Source 20 Candidates"
                 flowable:delegateExpression="${sourcingAgentDelegate}"/>
    <sequenceFlow sourceRef="sourcing" targetRef="shortlisting"/>

    <serviceTask id="shortlisting" name="Shortlist Top 5"
                 flowable:delegateExpression="${shortlistingAgentDelegate}"/>
    <sequenceFlow sourceRef="shortlisting" targetRef="recruiterReview"/>

    <userTask id="recruiterReview" name="Recruiter Confirms Interview Times"
              flowable:assignee="${recruiterEmail}"/>
    <sequenceFlow sourceRef="recruiterReview" targetRef="emailScheduling"/>

    <serviceTask id="emailScheduling" name="Send Invitations"
                 flowable:delegateExpression="${emailSchedulingAgentDelegate}"/>
    <sequenceFlow sourceRef="emailScheduling" targetRef="waitTimer"/>

    <intermediateCatchEvent id="waitTimer">
      <timerEventDefinition>
        <timeDate>${firstInterviewTime}</timeDate>
      </timerEventDefinition>
    </intermediateCatchEvent>
    <sequenceFlow sourceRef="waitTimer" targetRef="interviews"/>

    <serviceTask id="interviews" name="AI Video Interviews (x3)"
                 flowable:delegateExpression="${interviewAgentDelegate}"
                 flowable:async="true"/>
    <sequenceFlow sourceRef="interviews" targetRef="feedback"/>

    <serviceTask id="feedback" name="Generate Feedback Reports"
                 flowable:delegateExpression="${feedbackAgentDelegate}"/>
    <sequenceFlow sourceRef="feedback" targetRef="finalDecision"/>

    <userTask id="finalDecision" name="Recruiter Final Decision"
              flowable:assignee="${recruiterEmail}"/>
    <sequenceFlow sourceRef="finalDecision" targetRef="end"/>

    <endEvent id="end"/>
  </process>
</definitions>
```

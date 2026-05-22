# ARCHITECTURE.md — Module Layout, Pipeline Flow & Kafka Config

> **Load this file when:** working on the orchestrator, Kafka config,
> BPM process, inter-module wiring, or WebSocket setup.

---

## MAVEN MODULE RESPONSIBILITIES

```
talentflow-ai/
│
├── talentflow-core/
│   Shared by all modules. Contains:
│   - JPA entities (see ENTITIES.md)
│   - Kafka event records (domain events)
│   - Spring Data JPA repositories
│   - Common DTOs and utility classes
│   - Flyway migration scripts
│   - JsonbConverter, StringArrayConverter (JPA attribute converters)
│
├── talentflow-agent-sourcing/
│   Agent 1 — sources 20 candidates from platforms.
│   See: agents/AGENT_SOURCING.md
│
├── talentflow-agent-shortlisting/
│   Agent 2 — pgvector cosine similarity + skills scoring → top 5.
│   See: agents/AGENT_SHORTLISTING.md
│
├── talentflow-agent-email/
│   Agent 3 — Daily.co rooms + Google Calendar + Gmail invitations.
│   See: agents/AGENT_EMAIL.md
│
├── talentflow-agent-interview/
│   Agent 4 — Quartz-triggered live interview, AssemblyAI transcription.
│   See: agents/AGENT_INTERVIEW.md
│
├── talentflow-agent-feedback/
│   Agent 5 — Claude transcript scoring → PDF report via JMIX Reports.
│   See: agents/AGENT_FEEDBACK.md
│
├── talentflow-orchestrator/
│   Pipeline state machine + Kafka listeners + Flowable BPM delegate beans.
│   Coordinates stage transitions. Does NOT call agent methods directly.
│
└── talentflow-app/
    JMIX main application. Includes:
    - TalentFlowApplication.java (@SpringBootApplication)
    - All JMIX Vaadin UI screens (see UI_SCREENS.md)
    - JMIX security roles (see SECURITY.md)
    - JMIX Reports templates
    - application.properties
    - Flowable BPMN XML process definitions
```

---

## KAFKA TOPIC DEFINITIONS

```java
// KafkaTopicConfig.java — in talentflow-orchestrator

@Configuration
public class KafkaTopicConfig {

    @Bean public NewTopic candidatesSourced() {
        return TopicBuilder.name("talent.candidates.sourced").partitions(3).replicas(1).build();
    }
    @Bean public NewTopic candidatesShortlisted() {
        return TopicBuilder.name("talent.candidates.shortlisted").partitions(3).replicas(1).build();
    }
    @Bean public NewTopic interviewsScheduled() {
        return TopicBuilder.name("talent.interviews.scheduled").partitions(3).replicas(1).build();
    }
    @Bean public NewTopic interviewCompleted() {
        return TopicBuilder.name("talent.interview.completed").partitions(3).replicas(1).build();
    }
    @Bean public NewTopic feedbackReady() {
        return TopicBuilder.name("talent.feedback.ready").partitions(3).replicas(1).build();
    }
}
```

## KAFKA DOMAIN EVENTS — in `talentflow-core`

```java
// All events are Java records in com.talentflow.core.event

public record CandidatesSourcedException(UUID jobId, List<UUID> candidateIds, int count) {}
public record CandidatesShortlistedException(UUID jobId, List<UUID> candidateIds) {}
public record InterviewsScheduledException(UUID jobId, List<UUID> scheduleIds) {}
public record InterviewCompletedException(UUID sessionId, UUID candidateId, UUID jobId) {}
public record FeedbackReadyEvent(UUID reportId, UUID candidateId, UUID jobId) {}
```

---

## PIPELINE STATE MACHINE

```
Stage enum: SOURCING → SHORTLISTING → SCHEDULING → INTERVIEWING → FEEDBACK → COMPLETE

Each PipelineRun.stageStatus: IN_PROGRESS | COMPLETED | FAILED | WAITING

Transitions (Kafka-driven):
  talent.candidates.sourced     → SOURCING→COMPLETED, SHORTLISTING→IN_PROGRESS
  talent.candidates.shortlisted → SHORTLISTING→COMPLETED, SCHEDULING→IN_PROGRESS
  talent.interviews.scheduled   → SCHEDULING→COMPLETED, INTERVIEWING→WAITING
  talent.interview.completed    → INTERVIEWING→IN_PROGRESS (per candidate)
  talent.feedback.ready         → FEEDBACK→COMPLETED (when all 3 done → COMPLETE)
```

---

## FLOWABLE BPM PROCESS

File: `talentflow-app/src/main/resources/processes/recruitment-pipeline.bpmn20.xml`

Process ID: `recruitmentPipeline`

Delegate beans (all implement `org.flowable.engine.delegate.JavaDelegate`):
- `sourcingAgentDelegate` → calls `SourcingAgent.sourceCandidates()`
- `shortlistingAgentDelegate` → calls `ShortlistingAgent.shortlistCandidates()`
- `emailSchedulingAgentDelegate` → calls `EmailSchedulingAgent.scheduleInterviews()`
- `interviewAgentDelegate` → schedules Quartz jobs, doesn't run interview inline
- `feedbackAgentDelegate` → calls `FeedbackAgent.generateFeedback()`

Human task node: `recruiterReviewTask` — assigned to `${recruiterEmail}` process variable.
Timer event: `waitForInterviews` — fires at `${interviewScheduledTime}`.

---

## WEBSOCKET CONFIGURATION

```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").withSockJS();
    }
}
```

WebSocket topics used by Interview Agent:
- `/topic/interview/{sessionId}` — pushes questions and status to UI
- `/topic/pipeline/{jobId}` — pushes pipeline stage updates to dashboard

---

## QUARTZ INTERVIEW TRIGGER

```java
// Called by EmailSchedulingAgent after creating each InterviewSchedule

public void scheduleInterviewJob(InterviewSchedule schedule) {
    JobDetail job = JobBuilder.newJob(InterviewTriggerJob.class)
        .withIdentity("interview-" + schedule.getId())
        .usingJobData("scheduleId", schedule.getId().toString())
        .storeDurably()
        .build();

    Trigger trigger = TriggerBuilder.newTrigger()
        .withIdentity("trigger-" + schedule.getId())
        .startAt(Date.from(schedule.getScheduledAt()))
        .withSchedule(SimpleScheduleBuilder.simpleSchedule().withMisfireHandlingInstructionFireNow())
        .build();

    scheduler.scheduleJob(job, trigger);
}
```

---

## AOP AUDIT ANNOTATION

All agent action methods annotated with `@AgentAction` are intercepted by
`AgentAuditAspect` which writes an `AgentAuditLog` row in a new transaction.

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AgentAction {
    String value();     // action description, e.g. "SOURCE_CANDIDATES"
    String agent();     // agent name, e.g. "SourcingAgent"
}
```

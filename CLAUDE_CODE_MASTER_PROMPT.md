# CLAUDE_CODE_MASTER_PROMPT.md
## TalentFlow AI — Multi-Agent HR Recruitment Platform
### Primary Prompt for Claude Code

---

> **How to use this file:**
> Copy the section(s) below that match your current task and paste into Claude Code.
> Each prompt references specific context files — Claude Code will load only those files,
> keeping token usage minimal. Never paste all sections at once.

---

---

## ▶ PROMPT 0 — PROJECT BOOTSTRAP (run once)

```
You are a senior Java architect. Your task is to scaffold the TalentFlow AI
multi-agent HR recruitment platform.

First read CLAUDE.md for project identity, coding rules, and the full context
file map. Then read docs/STACK.md for all Maven POM specifications.

Create the complete Maven multi-module project structure:

talentflow-ai/
├── pom.xml                          (parent — from STACK.md)
├── talentflow-core/pom.xml
├── talentflow-agent-sourcing/pom.xml
├── talentflow-agent-shortlisting/pom.xml
├── talentflow-agent-email/pom.xml
├── talentflow-agent-interview/pom.xml
├── talentflow-agent-feedback/pom.xml
├── talentflow-orchestrator/pom.xml
└── talentflow-app/pom.xml

For each module also create:
- src/main/java/{package}/ directory structure per CLAUDE.md §5
- src/main/resources/ directory
- src/test/java/{package}/ directory

Then create the Maven wrapper: run `mvn wrapper:wrapper` equivalent.

After scaffolding verify: `./mvnw clean compile -DskipTests` must succeed
with no compilation errors before stopping.
```

---

## ▶ PROMPT 1 — DATABASE & ENTITIES

```
Read CLAUDE.md (mandatory first), then docs/SCHEMA.md, then docs/ENTITIES.md.

Tasks:
1. Create all Flyway SQL migration files V1 through V14 exactly as specified
   in docs/SCHEMA.md. Place them in:
   talentflow-core/src/main/resources/db/migration/

2. Create all JPA entity classes exactly as specified in docs/ENTITIES.md.
   Place them in: talentflow-core/src/main/java/com/talentflow/core/entity/

3. Create the two JPA AttributeConverters:
   - StringArrayConverter (List<String> ↔ PostgreSQL text[])
   - JsonbConverter (Map<String,Object> ↔ JSONB)
   Place in: com.talentflow.core.converter

4. Create all Spring Data JPA repositories as specified in docs/ENTITIES.md §REPOSITORIES.
   Place in: com.talentflow.core.repository

5. Create all Kafka domain event records as specified in docs/ARCHITECTURE.md §KAFKA DOMAIN EVENTS.
   Place in: com.talentflow.core.event

6. Create JobStatus, ScheduleStatus, SessionStatus, Recommendation enums.
   Place in: com.talentflow.core.entity (same package as entities)

After implementation: run `./mvnw test -pl talentflow-core` and fix any failures.
```

---

## ▶ PROMPT 2 — AGENT 1: SOURCING

```
Read CLAUDE.md (mandatory first), then agents/AGENT_SOURCING.md.
Also read docs/ENTITIES.md §Candidate and §CandidateEmbedding for entity details.

Tasks:
1. Create SourcingAiConfig.java — ChatClient bean with system prompt.

2. Create SourcingAgent.java — full implementation including:
   - sourceCandidates(UUID jobId) main method with @AgentAction annotation
   - extractKeywords() — Claude structured output to KeywordExtractionResult
   - searchAllPlatforms() — parallel virtual thread search
   - scoreAndRank() — per-candidate Claude scoring
   - persistCandidates() — save to DB + generate and store embeddings

3. Create all four platform search tools (GitHubSearchTool, LinkedInSearchTool,
   AngelListSearchTool, StackOverflowSearchTool) with:
   - @Retryable(maxAttempts=3) + exponential backoff
   - @CircuitBreaker(name="platformSearch") with fallback method
   - Proper HTTP client using Spring RestClient

4. Create all DTOs: KeywordExtractionResult, ScoredCandidate, RawCandidate, SourcingResult

5. Create AgentAction annotation and AgentAuditAspect (AOP) as specified
   in docs/ARCHITECTURE.md §AOP AUDIT ANNOTATION

Place all in: talentflow-agent-sourcing/src/main/java/com/talentflow/agent/sourcing/

After implementation verify it compiles: `./mvnw compile -pl talentflow-agent-sourcing`
```

---

## ▶ PROMPT 3 — AGENT 2: SHORTLISTING

```
Read CLAUDE.md (mandatory first), then agents/AGENT_SHORTLISTING.md.

Tasks:
1. Create ShortlistingAgent.java — full implementation including:
   - shortlistCandidates(UUID jobId) with @AgentAction annotation
   - computeScore() — cosine similarity (60%) + skills overlap (40%)
   - cosineSimilarity() — manual float[] computation
   - computeSkillsOverlap() — set intersection ratio
   - generateEmbedding() fallback if candidate has no stored embedding
   - Persist top 5 Shortlist records with rank_position

2. Add BenchmarkProfileRepository.findByJobDescriptionId() if not already in core.

3. Create ShortlistScore record and ShortlistResult record.

Place all in: talentflow-agent-shortlisting/src/main/java/com/talentflow/agent/shortlist/

Verify compilation: `./mvnw compile -pl talentflow-agent-shortlisting`
```

---

## ▶ PROMPT 4 — AGENT 3: EMAIL & SCHEDULING

```
Read CLAUDE.md (mandatory first), then agents/AGENT_EMAIL.md.
Also read modules/DEVOPS.md §application.properties for all config property names.

Tasks:
1. Create EmailSchedulingAgent.java — full implementation with @AgentAction.
   Include generatePersonalisedEmail() using Claude for personalised HTML body.

2. Create DailyCoService.java — Daily.co REST API integration:
   - POST https://api.daily.co/v1/rooms with Bearer auth
   - Configure room expiry to scheduledTime + 90 minutes
   - Enable cloud recording
   - Map response to VideoRoom record

3. Create GoogleCalendarService.java — Google Calendar API v3:
   - Use service account credentials from ${google.service-account.credentials-path}
   - Create event with attendee invite and video URL in description
   - Return event ID string

4. Create GmailService.java — Gmail API:
   - Domain-wide delegation with service account
   - Send HTML email with MimeMessage
   - Attach .ics calendar file

5. Create QuartzSchedulerService.java — scheduleInterviewJob() as specified
   in docs/ARCHITECTURE.md §QUARTZ INTERVIEW TRIGGER

6. Create Google API configuration bean (GoogleApiConfig.java) that builds
   Calendar and Gmail API clients from service account credentials file.

7. Create VideoRoom record, all necessary config @Value injections.

Place all in: talentflow-agent-email/src/main/java/com/talentflow/agent/email/

Verify compilation: `./mvnw compile -pl talentflow-agent-email`
```

---

## ▶ PROMPT 5 — AGENT 4: INTERVIEW

```
Read CLAUDE.md (mandatory first), then agents/AGENT_INTERVIEW.md.
Also read docs/ARCHITECTURE.md §WEBSOCKET CONFIGURATION.

Tasks:
1. Create WebSocketConfig.java — STOMP message broker configuration as specified
   in docs/ARCHITECTURE.md.

2. Create InterviewAgent.java — full implementation:
   - conductInterview(UUID scheduleId) with @AgentAction annotation
   - conductFollowUp() — Claude decides if follow-up needed, waits for answer
   - broadcast() helper — pushes SessionEvent to /topic/interview/{sessionId}
   - Full transcript building from all Q&A pairs

3. Create InterviewTriggerJob.java — Quartz Job implementation that
   validates schedule status before calling InterviewAgent.

4. Create AssemblyAiTranscriptionService.java:
   - startSession() — opens WebSocket to AssemblyAI, listens for FinalTranscript frames
   - waitForAnswer() — polls ConcurrentHashMap queue with 3-second silence detection
   - stopSession() — closes WebSocket, cleans up queues

5. Create all DTOs: FollowUpDecision, SessionEvent, InterviewResult.

Place all in: talentflow-agent-interview/src/main/java/com/talentflow/agent/interview/

Verify compilation: `./mvnw compile -pl talentflow-agent-interview`
```

---

## ▶ PROMPT 6 — AGENT 5: FEEDBACK

```
Read CLAUDE.md (mandatory first), then agents/AGENT_FEEDBACK.md.

Tasks:
1. Create FeedbackAgent.java — full implementation:
   - @KafkaListener on talent.interview.completed topic
   - generateFeedback(UUID sessionId) with @AgentAction annotation
   - evaluateTranscript() — Claude structured output to FeedbackScores record
     Use the exact scoring criteria prompts specified in AGENT_FEEDBACK.md
   - generateSummary() — Claude generates 150-200 word professional summary
   - deriveRecommendation() — threshold-based logic from overall score

2. Create JmixReportService.java — wrapper around JMIX Reports API:
   - generateFeedbackPdf(FeedbackReport report) → String (path)
   - Use report name "FeedbackReport" and pass reportId as parameter

3. Create FeedbackScores record with all @JsonProperty annotations.

4. Ensure Recommendation enum is in talentflow-core (with getLabel() method).

Place all in: talentflow-agent-feedback/src/main/java/com/talentflow/agent/feedback/

Verify compilation: `./mvnw compile -pl talentflow-agent-feedback`
```

---

## ▶ PROMPT 7 — ORCHESTRATOR & BPM

```
Read CLAUDE.md (mandatory first), then modules/ORCHESTRATOR.md.
Also read docs/ARCHITECTURE.md §PIPELINE STATE MACHINE and §KAFKA TOPIC DEFINITIONS.

Tasks:
1. Create KafkaTopicConfig.java — all 5 topic @Bean definitions.

2. Create RecruitmentPipelineOrchestrator.java — full implementation:
   - startPipeline(UUID jobId) — creates PipelineRun, starts sourcing on virtual thread
   - All @KafkaListener methods for stage transitions
   - updateStage() with REQUIRES_NEW transaction
   - onFeedbackReady() counts completed feedback reports → marks COMPLETE

3. Create all Flowable BPM delegate beans (5 classes, one per agent).

4. Create AgentAuditAspect.java — full @Around AOP implementation as specified
   in modules/ORCHESTRATOR.md §AOP AUDIT ASPECT

5. Create the Flowable BPMN XML file at:
   talentflow-app/src/main/resources/processes/recruitment-pipeline.bpmn20.xml
   Use the exact XML from modules/ORCHESTRATOR.md §FLOWABLE BPMN XML

Place all in: talentflow-orchestrator/src/main/java/com/talentflow/orchestrator/

Verify compilation: `./mvnw compile -pl talentflow-orchestrator`
```

---

## ▶ PROMPT 8 — JMIX APP MODULE & UI

```
Read CLAUDE.md (mandatory first), then modules/UI_SCREENS.md, modules/SECURITY.md,
and modules/DEVOPS.md.

Tasks:
1. Create TalentFlowApplication.java — @SpringBootApplication main class.

2. Create application.properties from modules/DEVOPS.md §application.properties
   Place at: talentflow-app/src/main/resources/application.properties

3. Create .env.example from modules/DEVOPS.md §.env.example
   Place at: talentflow-ai/.env.example

4. Create all 3 JMIX security role interfaces from modules/SECURITY.md.
   Place in: com.talentflow.app.security

5. Create all 5 JMIX Vaadin UI screen Java classes from modules/UI_SCREENS.md.
   Each screen needs:
   - Java @ViewController class
   - XML view descriptor with DataGrid / layout definitions
   Place in: com.talentflow.app.screen

6. Create MainLayout.java — JMIX main application layout with navigation menu.

7. Create fetch-plans.xml for lazy-loading JMIX UI data.

Verify: `./mvnw compile -pl talentflow-app`
Then run full build: `./mvnw clean install -DskipTests`
All 8 modules must compile successfully.
```

---

## ▶ PROMPT 9 — TESTS

```
Read CLAUDE.md (mandatory first), then modules/TESTING.md.

Tasks:
1. Create BaseIntegrationTest.java in each agent module's test package.
   Use Testcontainers with pgvector:pg16, cp-kafka:7.6.0, and redis:7-alpine.

2. Create SourcingAgentTest.java as specified in modules/TESTING.md with:
   - shouldSource20CandidatesAndPublishKafkaEvent
   - shouldHandlePlatformFailureGracefully

3. Create ShortlistingAgentTest.java with:
   - shouldSelectTop5ByWeightedScore
   - shouldComputeCosineSimilarityCorrectly (unit test, no containers needed)

4. Create FeedbackAgentTest.java as specified in modules/TESTING.md with:
   - shouldScoreAllFourDimensionsFromTranscript

5. Create application-test.properties for each module from modules/TESTING.md.

6. Run: `./mvnw verify`
   Fix all test failures before stopping.
```

---

## ▶ PROMPT 10 — DOCKER & FINAL VALIDATION

```
Read CLAUDE.md (mandatory first), then modules/DEVOPS.md.

Tasks:
1. Create docker-compose.yml at project root from modules/DEVOPS.md §docker-compose.yml

2. Create Dockerfile for talentflow-app:
   FROM eclipse-temurin:21-jre-alpine
   COPY talentflow-app/target/talentflow-app-*.jar app.jar
   ENTRYPOINT ["java", "-jar", "/app.jar"]

3. Create README.md at project root:
   - Prerequisites (Java 21, Maven 3.9, Docker)
   - Quick start: cp .env.example .env → fill values → docker-compose up -d → ./mvnw spring-boot:run
   - All 5 agent descriptions (one paragraph each)
   - Kafka topic list
   - API docs URL: http://localhost:8080/swagger-ui.html
   - JMIX UI URL:  http://localhost:8080

4. Final validation:
   a. `./mvnw clean install` — all modules compile and tests pass
   b. `docker-compose up -d` — all services healthy
   c. `./mvnw spring-boot:run -pl talentflow-app` — app starts on port 8080
   d. Flyway migrations run successfully
   e. http://localhost:8080 loads JMIX login screen
   f. http://localhost:8080/swagger-ui.html loads OpenAPI docs

Report any failures with the exact error and fix them.
```

---

## ▶ PROMPT 11 — FIX / DEBUG (use when hitting errors)

```
Read CLAUDE.md (mandatory first).

I am getting the following error:
[PASTE FULL STACK TRACE OR ERROR HERE]

The error is in module: [MODULE NAME]
The file involved is:   [FILE PATH]

Before fixing:
1. Check CLAUDE.md §4 MANDATORY CODING RULES to ensure the fix aligns
2. Load only the context file for the relevant agent/module (see CLAUDE.md §2)
3. Do not change unrelated files
4. After fixing, run: `./mvnw compile -pl [module-name]` to verify

Then apply the minimal fix.
```

---

## ▶ PROMPT 12 — ADD A NEW FEATURE

```
Read CLAUDE.md (mandatory first).
Then load only the context file(s) relevant to the feature area.

Feature to add: [DESCRIBE FEATURE]
Affected module: [MODULE NAME]
Related context files to load: [e.g. agents/AGENT_FEEDBACK.md, docs/SCHEMA.md]

Requirements:
- Follow all rules in CLAUDE.md §4
- Add a Flyway migration if a new DB column/table is needed (next V number)
- Add the corresponding entity field or new entity
- Write at least one integration test in the affected module's test package
- Update the relevant context .md file with the new method signatures
  so future Claude Code sessions stay in sync

After implementation: `./mvnw verify -pl [module-name]`
```

---

## TOKEN USAGE GUIDE

| Task | Files to load | ~Tokens |
|------|--------------|---------|
| Fix a compile error in SourcingAgent | CLAUDE.md + AGENT_SOURCING.md | ~3k |
| Add Flyway migration V15 | CLAUDE.md + SCHEMA.md | ~2.5k |
| Implement FeedbackAgent | CLAUDE.md + AGENT_FEEDBACK.md + ENTITIES.md | ~5k |
| Full bootstrap (Prompt 0) | CLAUDE.md + STACK.md | ~4k |
| Full DB + entities (Prompt 1) | CLAUDE.md + SCHEMA.md + ENTITIES.md | ~6k |
| Full pipeline wiring (Prompt 7) | CLAUDE.md + ORCHESTRATOR.md + ARCHITECTURE.md | ~5k |

**Never load all 14 context files in one session** — use the per-prompt
file lists above to stay under 10k input tokens per task.

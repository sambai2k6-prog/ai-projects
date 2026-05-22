# AGENT_INTERVIEW.md — Agent 4: AI Video Interview Conductor

> **Load this file when:** implementing the live interview agent.
> **Depends on:** `docs/ENTITIES.md` (InterviewSession, InterviewAnswer, InterviewQuestion)
> Package: `com.talentflow.agent.interview`

---

## RESPONSIBILITY

Activated by Quartz at the scheduled time. Conducts the full AI-driven
interview: asks questions sequentially via WebSocket, transcribes answers
in real-time via AssemblyAI, generates follow-ups using Claude, persists
all answers and full transcript, and emits a Kafka completion event.

---

## QUARTZ JOB

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class InterviewTriggerJob implements Job {

    @Autowired private InterviewAgent interviewAgent;
    @Autowired private InterviewScheduleRepository scheduleRepo;

    @Override
    public void execute(JobExecutionContext context) {
        UUID scheduleId = UUID.fromString(
            context.getMergedJobDataMap().getString("scheduleId"));

        InterviewSchedule schedule = scheduleRepo.findById(scheduleId)
            .orElseThrow(() -> new RuntimeException("Schedule not found: " + scheduleId));

        if (schedule.getStatus() != ScheduleStatus.SCHEDULED) {
            log.warn("[InterviewTrigger] Schedule {} is not in SCHEDULED state, skipping", scheduleId);
            return;
        }

        schedule.setStatus(ScheduleStatus.IN_PROGRESS);
        scheduleRepo.save(schedule);

        interviewAgent.conductInterview(scheduleId);
    }
}
```

---

## MAIN AGENT CLASS

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class InterviewAgent {

    private final ChatClient sourcingChatClient;
    private final AssemblyAiTranscriptionService transcriptionService;
    private final InterviewSessionRepository sessionRepo;
    private final InterviewAnswerRepository answerRepo;
    private final InterviewQuestionRepository questionRepo;
    private final InterviewScheduleRepository scheduleRepo;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final SimpMessagingTemplate websocket;

    @AgentAction(value = "CONDUCT_INTERVIEW", agent = "InterviewAgent")
    @Transactional
    public InterviewResult conductInterview(UUID scheduleId) {

        InterviewSchedule schedule = scheduleRepo.findById(scheduleId).orElseThrow();
        Candidate candidate = schedule.getCandidate();
        List<InterviewQuestion> questions = questionRepo
            .findByJobDescriptionIdAndIsActiveTrueOrderByOrderIndex(
                schedule.getJobDescription().getId());

        // Create session record
        InterviewSession session = new InterviewSession();
        session.setSchedule(schedule);
        session.setCandidate(candidate);
        session.setStartedAt(Instant.now());
        session.setSessionStatus(SessionStatus.IN_PROGRESS);
        session = sessionRepo.save(session);

        // Notify UI: session started
        broadcast(session.getId(), new SessionEvent("STARTED", candidate.getFullName(), null, 0));

        // Start transcription session
        transcriptionService.startSession(session.getId(), schedule.getVideoRoomId());

        StringBuilder transcript = new StringBuilder();
        List<InterviewAnswer> answers = new ArrayList<>();

        // Conduct question by question
        for (int i = 0; i < questions.size(); i++) {
            InterviewQuestion question = questions.get(i);

            // Push question to video UI via WebSocket
            broadcast(session.getId(),
                new SessionEvent("QUESTION", question.getQuestionText(),
                    question.getCategory(), i + 1));

            // Wait for transcribed answer
            String answerText = transcriptionService.waitForAnswer(session.getId(), 120);
            if (answerText == null || answerText.isBlank()) answerText = "[No response captured]";

            // Generate follow-up if answer is shallow
            String followUpAnswer = conductFollowUp(session.getId(), question, answerText);
            if (followUpAnswer != null) {
                answerText = answerText + "\n\n[Follow-up] " + followUpAnswer;
            }

            // Persist answer
            InterviewAnswer answer = new InterviewAnswer();
            answer.setSession(session);
            answer.setQuestion(question);
            answer.setAnswerText(answerText);
            answer.setRecordedAt(Instant.now());
            answers.add(answerRepo.save(answer));

            transcript.append("Q").append(i + 1).append(": ")
                .append(question.getQuestionText()).append("\n")
                .append("A: ").append(answerText).append("\n\n");
        }

        // Close transcription
        transcriptionService.stopSession(session.getId());

        // Finalise session
        session.setEndedAt(Instant.now());
        session.setFullTranscript(transcript.toString());
        session.setSessionStatus(SessionStatus.COMPLETED);
        sessionRepo.save(session);

        schedule.setStatus(ScheduleStatus.COMPLETED);
        scheduleRepo.save(schedule);

        broadcast(session.getId(), new SessionEvent("COMPLETED", null, null, questions.size()));

        kafkaTemplate.send("talent.interview.completed",
            new InterviewCompletedException(session.getId(),
                candidate.getId(), schedule.getJobDescription().getId()));

        log.info("[InterviewAgent] Session {} completed for candidate {}",
            session.getId(), candidate.getFullName());

        return new InterviewResult(session.getId(), answers, transcript.toString());
    }

    private String conductFollowUp(UUID sessionId, InterviewQuestion question, String answer) {
        if (answer.length() < 60) return null; // too short to follow up

        FollowUpDecision decision = sourcingChatClient.prompt()
            .system("""
                You are a technical interviewer. Decide if the candidate's answer
                requires a follow-up to get more specific detail or a concrete example.
                Return ONLY valid JSON:
                {"needsFollowUp": true, "followUpQuestion": "specific follow-up question"}
                or {"needsFollowUp": false, "followUpQuestion": null}
                """)
            .user("Question: " + question.getQuestionText() + "\nAnswer: " + answer)
            .call()
            .entity(FollowUpDecision.class);

        if (!decision.needsFollowUp() || decision.followUpQuestion() == null) return null;

        broadcast(sessionId, new SessionEvent("FOLLOW_UP", decision.followUpQuestion(), null, -1));
        return transcriptionService.waitForAnswer(sessionId, 90);
    }

    private void broadcast(UUID sessionId, SessionEvent event) {
        websocket.convertAndSend("/topic/interview/" + sessionId, event);
    }
}
```

---

## ASSEMBLYAI TRANSCRIPTION SERVICE

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class AssemblyAiTranscriptionService {
    // Connects to AssemblyAI Streaming Speech-to-Text via WebSocket
    // Audio stream comes from Daily.co recording webhook or browser MediaRecorder API

    @Value("${assemblyai.api-key}")   private String apiKey;
    @Value("${assemblyai.realtime-url}") private String realtimeUrl;

    private final Map<UUID, BlockingQueue<String>> answerQueues = new ConcurrentHashMap<>();
    private final Map<UUID, WebSocketSession> wsSessions = new ConcurrentHashMap<>();

    public void startSession(UUID sessionId, String videoRoomId) {
        // 1. Open WebSocket to AssemblyAI realtime endpoint
        // 2. Send auth token: {"token": apiKey}
        // 3. Listen for {"message_type":"FinalTranscript","text":"..."} frames
        // 4. Put each FinalTranscript text into answerQueues.get(sessionId)
        answerQueues.put(sessionId, new LinkedBlockingQueue<>());
    }

    public String waitForAnswer(UUID sessionId, int timeoutSeconds) {
        // Poll the queue until silence detected or timeout reached
        // Silence detection: no new FinalTranscript for 3 seconds = answer complete
        try {
            BlockingQueue<String> queue = answerQueues.get(sessionId);
            StringBuilder answer = new StringBuilder();
            String segment;
            long deadline = System.currentTimeMillis() + (timeoutSeconds * 1000L);

            while (System.currentTimeMillis() < deadline) {
                segment = queue.poll(3, TimeUnit.SECONDS);
                if (segment == null) break; // 3-second silence = answer complete
                answer.append(segment).append(" ");
            }
            return answer.toString().trim();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    public void stopSession(UUID sessionId) {
        WebSocketSession ws = wsSessions.remove(sessionId);
        if (ws != null && ws.isOpen()) {
            try { ws.close(); } catch (Exception ignored) {}
        }
        answerQueues.remove(sessionId);
    }
}
```

---

## DTOs

```java
public record FollowUpDecision(
    @JsonProperty("needsFollowUp")      boolean needsFollowUp,
    @JsonProperty("followUpQuestion")   String followUpQuestion
) {}

public record SessionEvent(
    String type,        // STARTED | QUESTION | FOLLOW_UP | COMPLETED
    String content,     // question text or candidate name
    String category,    // question category
    int questionNumber
) {}

public record InterviewResult(
    UUID sessionId,
    List<InterviewAnswer> answers,
    String fullTranscript
) {}
```

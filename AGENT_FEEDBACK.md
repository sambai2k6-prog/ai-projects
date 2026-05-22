# AGENT_FEEDBACK.md — Agent 5: Interview Feedback & Scoring

> **Load this file when:** implementing the feedback agent or PDF report generation.
> **Depends on:** `docs/ENTITIES.md` (FeedbackReport, InterviewSession)
> Package: `com.talentflow.agent.feedback`

---

## RESPONSIBILITY

Triggered by `talent.interview.completed` Kafka event. Analyses the full
transcript with Claude, scores 4 dimensions (communication, accuracy,
confidence, team player), generates a written summary, determines a
recommendation, persists the report, and triggers PDF generation via JMIX Reports.

---

## MAIN AGENT CLASS

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class FeedbackAgent {

    private final ChatClient sourcingChatClient;
    private final FeedbackReportRepository feedbackRepo;
    private final InterviewSessionRepository sessionRepo;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final JmixReportService jmixReportService;

    @KafkaListener(topics = "talent.interview.completed", groupId = "feedback-agent")
    public void onInterviewCompleted(InterviewCompletedException event) {
        generateFeedback(event.sessionId());
    }

    @AgentAction(value = "GENERATE_FEEDBACK", agent = "FeedbackAgent")
    @Transactional
    public FeedbackReport generateFeedback(UUID sessionId) {

        InterviewSession session = sessionRepo.findById(sessionId).orElseThrow();
        String transcript = session.getFullTranscript();

        if (transcript == null || transcript.isBlank()) {
            log.error("[FeedbackAgent] Empty transcript for session {}", sessionId);
            throw new IllegalStateException("Transcript is empty for session " + sessionId);
        }

        // 1 — Score all 4 dimensions via Claude structured output
        FeedbackScores scores = evaluateTranscript(transcript);
        log.info("[FeedbackAgent] Scores for session {}: overall={}", sessionId, scores.overall());

        // 2 — Generate written AI summary
        String summary = generateSummary(transcript, scores);

        // 3 — Derive recommendation
        Recommendation recommendation = deriveRecommendation(scores.overall());

        // 4 — Persist report
        FeedbackReport report = new FeedbackReport();
        report.setSession(session);
        report.setCandidate(session.getCandidate());
        report.setCommunicationScore(scores.communication());
        report.setAccuracyScore(scores.accuracy());
        report.setConfidenceScore(scores.confidence());
        report.setTeamPlayerScore(scores.teamPlayer());
        report.setOverallScore(scores.overall());
        report.setAiSummary(summary);
        report.setStrengths(scores.strengths());
        report.setImprovements(scores.improvements());
        report.setRecommendation(recommendation);
        report.setRecommendationNotes(recommendation.getLabel() + ": " + summary.substring(0, Math.min(200, summary.length())));
        report = feedbackRepo.save(report);

        // 5 — Generate PDF via JMIX Reports
        String pdfPath = jmixReportService.generateFeedbackPdf(report);
        report.setPdfReportPath(pdfPath);
        feedbackRepo.save(report);

        // 6 — Emit Kafka event
        kafkaTemplate.send("talent.feedback.ready",
            new FeedbackReadyEvent(report.getId(),
                session.getCandidate().getId(),
                session.getSchedule().getJobDescription().getId()));

        return report;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CLAUDE PROMPTS
    // ─────────────────────────────────────────────────────────────────────────

    private FeedbackScores evaluateTranscript(String transcript) {
        return sourcingChatClient.prompt()
            .system("""
                You are a senior HR evaluation expert. Analyse the interview transcript
                and score the candidate on 4 dimensions (each 0.0–100.0).
                
                SCORING CRITERIA:
                
                communication (clarity, structure, vocabulary, ability to explain simply,
                               active listening indicators)
                
                accuracy      (technical correctness, relevance to questions, use of
                               specific examples, depth of knowledge)
                
                confidence    (decisiveness, handling tough questions, consistency,
                               willingness to admit gaps honestly)
                
                teamPlayer    (references to collaboration, appropriate "we" vs "I",
                               empathy, conflict resolution examples)
                
                Return ONLY valid JSON — no markdown, no extra keys:
                {
                  "communication": 87.5,
                  "accuracy":      82.0,
                  "confidence":    79.0,
                  "teamPlayer":    90.0,
                  "overall":       84.6,
                  "strengths":     ["strength 1", "strength 2", "strength 3"],
                  "improvements":  ["area 1", "area 2"],
                  "keyQuotes": {
                    "communication": "short direct quote from transcript",
                    "teamPlayer":    "short direct quote from transcript"
                  }
                }
                """)
            .user("Full Interview Transcript:\n\n" + transcript)
            .call()
            .entity(FeedbackScores.class);
    }

    private String generateSummary(String transcript, FeedbackScores scores) {
        return sourcingChatClient.prompt()
            .system("""
                Write a professional 150-200 word interview assessment for an HR report.
                Be objective, specific, and evidence-based. Reference actual answers
                from the transcript using paraphrase, not direct quotes.
                Do not use filler phrases like "overall" or "in conclusion".
                Return only the summary paragraph — no headings, no JSON.
                """)
            .user("Transcript:\n" + transcript
                + "\n\nScores: communication=" + scores.communication()
                + ", accuracy=" + scores.accuracy()
                + ", confidence=" + scores.confidence()
                + ", teamPlayer=" + scores.teamPlayer())
            .call()
            .content();
    }

    private Recommendation deriveRecommendation(BigDecimal overall) {
        double score = overall.doubleValue();
        if (score >= 85) return Recommendation.STRONGLY_RECOMMEND;
        if (score >= 75) return Recommendation.RECOMMEND;
        if (score >= 60) return Recommendation.CONDITIONAL;
        return Recommendation.DO_NOT_RECOMMEND;
    }
}
```

---

## JMIX REPORT SERVICE

```java
@Service
@RequiredArgsConstructor
public class JmixReportService {
    // Uses JMIX Reports add-on to generate PDF from a template
    // Template: talentflow-app/src/main/resources/reports/feedback-report.xlsx
    // (JMIX Reports uses XLSX/DOCX as source templates → exports to PDF)

    private final Reports reports; // io.jmix.reports.Reports

    public String generateFeedbackPdf(FeedbackReport report) {
        ReportOutputDocument doc = reports.createReport(
            "FeedbackReport",
            Map.of("reportId", report.getId().toString()),
            ReportOutputType.PDF
        );
        String path = "/reports/feedback/" + report.getId() + ".pdf";
        // Save doc.getContent() to file storage
        return path;
    }
}
```

---

## DTOs

```java
public record FeedbackScores(
    @JsonProperty("communication")  BigDecimal communication,
    @JsonProperty("accuracy")       BigDecimal accuracy,
    @JsonProperty("confidence")     BigDecimal confidence,
    @JsonProperty("teamPlayer")     BigDecimal teamPlayer,
    @JsonProperty("overall")        BigDecimal overall,
    @JsonProperty("strengths")      List<String> strengths,
    @JsonProperty("improvements")   List<String> improvements,
    @JsonProperty("keyQuotes")      Map<String, String> keyQuotes
) {}

// Recommendation enum — in talentflow-core:
public enum Recommendation {
    STRONGLY_RECOMMEND("Strongly Recommend — proceed to offer"),
    RECOMMEND("Recommend — proceed to final round"),
    CONDITIONAL("Conditional — further assessment needed"),
    DO_NOT_RECOMMEND("Do Not Recommend");

    private final String label;
    Recommendation(String label) { this.label = label; }
    public String getLabel() { return label; }
}
```

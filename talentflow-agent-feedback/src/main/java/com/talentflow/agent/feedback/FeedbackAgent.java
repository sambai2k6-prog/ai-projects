package com.talentflow.agent.feedback;

import com.talentflow.core.annotation.AgentAction;
import com.talentflow.core.entity.FeedbackReport;
import com.talentflow.core.entity.InterviewSession;
import com.talentflow.core.entity.enums.Recommendation;
import com.talentflow.core.event.FeedbackReadyEvent;
import com.talentflow.core.event.InterviewCompletedException;
import com.talentflow.core.repository.FeedbackReportRepository;
import com.talentflow.core.repository.InterviewSessionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class FeedbackAgent {

    private final ChatClient feedbackChatClient;
    private final FeedbackReportRepository feedbackReportRepository;
    private final InterviewSessionRepository interviewSessionRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @KafkaListener(topics = "talent.interview.completed", groupId = "feedback-agent")
    public void onInterviewCompleted(InterviewCompletedException event) {
        log.info("[FeedbackAgent] Received InterviewCompletedException for session {}", event.sessionId());
        try {
            generateFeedback(event.sessionId());
        } catch (Exception e) {
            log.error("[FeedbackAgent] Failed to generate feedback for session {}: {}",
                    event.sessionId(), e.getMessage());
        }
    }

    @AgentAction(value = "GENERATE_FEEDBACK", agent = "FeedbackAgent")
    @Transactional
    public FeedbackReport generateFeedback(UUID sessionId) {
        log.info("[FeedbackAgent] Generating feedback for session {}", sessionId);

        // Step 1: Load InterviewSession
        InterviewSession session = interviewSessionRepository.findById(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Interview session not found: " + sessionId));

        String transcript = session.getFullTranscript();
        if (transcript == null || transcript.isBlank()) {
            log.error("[FeedbackAgent] Empty transcript for session {}", sessionId);
            throw new IllegalStateException("Transcript is empty for session " + sessionId);
        }

        log.debug("[FeedbackAgent] Transcript length: {} chars", transcript.length());

        // Step 2: Evaluate transcript — get all dimension scores
        FeedbackScores scores = evaluateTranscript(transcript);
        log.info("[FeedbackAgent] Scores for session {}: overall={}", sessionId, scores.overall());

        // Step 3: Generate written AI summary
        String summary = generateSummary(transcript, scores);

        // Step 4: Derive recommendation from overall score
        Recommendation recommendation = deriveRecommendation(scores.overall());
        log.info("[FeedbackAgent] Recommendation for session {}: {}", sessionId, recommendation);

        // Step 5: Build and save FeedbackReport
        FeedbackReport report = new FeedbackReport();
        report.setSession(session);
        report.setCandidate(session.getCandidate());
        report.setCommunicationScore(scores.communication());
        report.setAccuracyScore(scores.accuracy());
        report.setConfidenceScore(scores.confidence());
        report.setTeamPlayerScore(scores.teamPlayer());
        report.setOverallScore(scores.overall());
        report.setAiSummary(summary);
        report.setStrengths(scores.strengths() != null ? scores.strengths() : Collections.emptyList());
        report.setImprovements(scores.improvements() != null ? scores.improvements() : Collections.emptyList());
        report.setRecommendation(recommendation);
        report.setRecommendationNotes(
                recommendation.getLabel() + ": " +
                summary.substring(0, Math.min(200, summary.length())));
        FeedbackReport saved = feedbackReportRepository.save(report);
        log.info("[FeedbackAgent] FeedbackReport {} saved for session {}", saved.getId(), sessionId);

        // Step 6: Publish FeedbackReadyEvent
        FeedbackReadyEvent event = new FeedbackReadyEvent(
                saved.getId(),
                session.getCandidate().getId(),
                session.getSchedule().getJobDescription().getId()
        );
        kafkaTemplate.send("talent.feedback.ready", sessionId.toString(), event);
        log.info("[FeedbackAgent] Published FeedbackReadyEvent for session {}", sessionId);

        return saved;
    }

    private FeedbackScores evaluateTranscript(String transcript) {
        log.debug("[FeedbackAgent] Evaluating transcript via Claude");
        return feedbackChatClient.prompt()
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
        log.debug("[FeedbackAgent] Generating summary via Claude");
        return feedbackChatClient.prompt()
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
        if (overall == null) {
            log.warn("[FeedbackAgent] Overall score is null — defaulting to DO_NOT_RECOMMEND");
            return Recommendation.DO_NOT_RECOMMEND;
        }
        double score = overall.doubleValue();
        if (score >= 85.0) {
            return Recommendation.STRONGLY_RECOMMEND;
        } else if (score >= 75.0) {
            return Recommendation.RECOMMEND;
        } else if (score >= 60.0) {
            return Recommendation.CONDITIONAL;
        } else {
            return Recommendation.DO_NOT_RECOMMEND;
        }
    }
}

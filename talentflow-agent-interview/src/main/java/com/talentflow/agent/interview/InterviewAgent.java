package com.talentflow.agent.interview;

import com.talentflow.core.annotation.AgentAction;
import com.talentflow.core.entity.Candidate;
import com.talentflow.core.entity.InterviewAnswer;
import com.talentflow.core.entity.InterviewQuestion;
import com.talentflow.core.entity.InterviewSchedule;
import com.talentflow.core.entity.InterviewSession;
import com.talentflow.core.entity.enums.ScheduleStatus;
import com.talentflow.core.entity.enums.SessionStatus;
import com.talentflow.core.event.InterviewCompletedException;
import com.talentflow.core.repository.InterviewAnswerRepository;
import com.talentflow.core.repository.InterviewQuestionRepository;
import com.talentflow.core.repository.InterviewScheduleRepository;
import com.talentflow.core.repository.InterviewSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class InterviewAgent {

    private final ChatClient sourcingChatClient;
    private final AssemblyAiTranscriptionService transcriptionService;
    private final InterviewSessionRepository sessionRepository;
    private final InterviewAnswerRepository answerRepository;
    private final InterviewQuestionRepository questionRepository;
    private final InterviewScheduleRepository scheduleRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final SimpMessagingTemplate websocket;

    @AgentAction(value = "CONDUCT_INTERVIEW", agent = "InterviewAgent")
    @Transactional
    public InterviewResult conductInterview(UUID scheduleId) {
        log.info("[InterviewAgent] Conducting interview for scheduleId={}", scheduleId);

        InterviewSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleId));

        Candidate candidate = schedule.getCandidate();
        UUID jobId = schedule.getJobDescription().getId();

        // Load active questions ordered by orderIndex
        List<InterviewQuestion> questions = questionRepository
                .findByJobDescriptionIdAndIsActiveTrueOrderByOrderIndex(jobId);

        if (questions.isEmpty()) {
            log.warn("[InterviewAgent] No active questions found for job {}", jobId);
        }

        // Create InterviewSession
        InterviewSession session = new InterviewSession();
        session.setSchedule(schedule);
        session.setCandidate(candidate);
        session.setStartedAt(Instant.now());
        session.setSessionStatus(SessionStatus.IN_PROGRESS);
        session = sessionRepository.save(session);
        UUID sessionId = session.getId();
        log.info("[InterviewAgent] Created session {} for candidate {}", sessionId, candidate.getFullName());

        // Broadcast STARTED event
        broadcast(sessionId, new SessionEvent("STARTED", candidate.getFullName(), null, 0));

        // Start AssemblyAI transcription session
        transcriptionService.startSession(sessionId, schedule.getVideoRoomId());

        StringBuilder transcript = new StringBuilder();
        List<InterviewAnswer> answers = new ArrayList<>();

        // Conduct each question in sequence
        for (int i = 0; i < questions.size(); i++) {
            InterviewQuestion question = questions.get(i);
            int questionNumber = i + 1;
            log.info("[InterviewAgent] Asking question {}/{}: {}", questionNumber, questions.size(),
                    question.getQuestionText().substring(0, Math.min(80, question.getQuestionText().length())));

            // Broadcast question to UI
            broadcast(sessionId, new SessionEvent(
                    "QUESTION",
                    question.getQuestionText(),
                    question.getCategory(),
                    questionNumber
            ));

            // Wait for answer (120 second timeout)
            String answerText = transcriptionService.waitForAnswer(sessionId, 120);
            if (answerText == null || answerText.isBlank()) {
                log.warn("[InterviewAgent] No response captured for question {}", questionNumber);
                answerText = "[No response captured]";
            }

            // Conduct follow-up if answer has substance
            if (answerText.length() >= 60) {
                String followUpAnswer = conductFollowUp(sessionId, question, answerText);
                if (followUpAnswer != null && !followUpAnswer.isBlank()) {
                    answerText = answerText + "\n\n[Follow-up] " + followUpAnswer;
                }
            }

            // Append to transcript
            transcript.append("Q").append(questionNumber).append(": ")
                    .append(question.getQuestionText()).append("\n")
                    .append("A: ").append(answerText).append("\n\n");

            // Persist answer
            InterviewAnswer answer = new InterviewAnswer();
            answer.setSession(session);
            answer.setQuestion(question);
            answer.setAnswerText(answerText);
            answer.setRecordedAt(Instant.now());
            answers.add(answerRepository.save(answer));

            log.debug("[InterviewAgent] Saved answer for question {}", questionNumber);
        }

        // Stop transcription
        transcriptionService.stopSession(sessionId);

        // Finalise session
        session.setEndedAt(Instant.now());
        session.setFullTranscript(transcript.toString());
        session.setSessionStatus(SessionStatus.COMPLETED);
        sessionRepository.save(session);
        log.info("[InterviewAgent] Session {} completed", sessionId);

        // Update schedule status
        schedule.setStatus(ScheduleStatus.COMPLETED);
        scheduleRepository.save(schedule);

        // Broadcast COMPLETED event
        broadcast(sessionId, new SessionEvent("COMPLETED", null, null, questions.size()));

        // Publish Kafka event for FeedbackAgent
        InterviewCompletedException event = new InterviewCompletedException(
                sessionId,
                candidate.getId(),
                schedule.getJobDescription().getId()
        );
        kafkaTemplate.send("talent.interview.completed", sessionId.toString(), event);
        log.info("[InterviewAgent] Published InterviewCompletedException for session {}", sessionId);

        return new InterviewResult(sessionId, answers, transcript.toString());
    }

    /**
     * Decides whether a follow-up question is needed and, if so, collects the answer.
     *
     * @return follow-up answer text, or {@code null} if no follow-up was needed
     */
    private String conductFollowUp(UUID sessionId, InterviewQuestion question, String answer) {
        try {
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

            if (decision == null || !decision.needsFollowUp() || decision.followUpQuestion() == null) {
                return null;
            }

            log.debug("[InterviewAgent] Follow-up generated: {}", decision.followUpQuestion());
            broadcast(sessionId, new SessionEvent("FOLLOW_UP", decision.followUpQuestion(), null, -1));

            String followUpAnswer = transcriptionService.waitForAnswer(sessionId, 90);
            return (followUpAnswer != null && !followUpAnswer.isBlank()) ? followUpAnswer : null;

        } catch (Exception e) {
            log.error("[InterviewAgent] Follow-up generation failed: {}", e.getMessage());
            return null;
        }
    }

    private void broadcast(UUID sessionId, SessionEvent event) {
        try {
            websocket.convertAndSend("/topic/interview/" + sessionId, event);
            log.debug("[InterviewAgent] Broadcast {} event to session {}", event.type(), sessionId);
        } catch (Exception e) {
            log.error("[InterviewAgent] Failed to broadcast event {} to session {}: {}",
                    event.type(), sessionId, e.getMessage());
        }
    }
}

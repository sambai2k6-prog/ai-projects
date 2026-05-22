package com.talentflow.agent.interview;

/**
 * WebSocket event broadcast to clients during an interview session.
 *
 * <p>Possible {@code type} values: STARTED, QUESTION, FOLLOW_UP, COMPLETED
 */
public record SessionEvent(
        String type,
        String content,
        String category,
        int questionNumber
) {}

package com.talentflow.agent.interview;

import com.talentflow.core.entity.InterviewAnswer;

import java.util.List;
import java.util.UUID;

public record InterviewResult(
        UUID sessionId,
        List<InterviewAnswer> answers,
        String fullTranscript
) {}

package com.talentflow.core.event;

import java.util.UUID;

public record InterviewCompletedException(UUID sessionId, UUID candidateId, UUID jobId) {}

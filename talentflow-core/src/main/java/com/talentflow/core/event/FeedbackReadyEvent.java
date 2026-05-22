package com.talentflow.core.event;

import java.util.UUID;

public record FeedbackReadyEvent(UUID reportId, UUID candidateId, UUID jobId) {}

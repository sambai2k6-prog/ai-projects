package com.talentflow.core.event;

import java.util.List;
import java.util.UUID;

public record InterviewsScheduledException(UUID jobId, List<UUID> scheduleIds) {}

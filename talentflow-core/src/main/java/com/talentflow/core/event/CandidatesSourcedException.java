package com.talentflow.core.event;

import java.util.List;
import java.util.UUID;

public record CandidatesSourcedException(UUID jobId, List<UUID> candidateIds, int count) {}

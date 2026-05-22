package com.talentflow.core.event;

import java.util.List;
import java.util.UUID;

public record CandidatesShortlistedException(UUID jobId, List<UUID> candidateIds) {}

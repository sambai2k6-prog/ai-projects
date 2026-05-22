package com.talentflow.agent.sourcing.dto;

import com.talentflow.core.entity.Candidate;

import java.util.List;
import java.util.UUID;

public record SourcingResult(UUID jobId, List<Candidate> candidates) {
    public int count() {
        return candidates != null ? candidates.size() : 0;
    }
}

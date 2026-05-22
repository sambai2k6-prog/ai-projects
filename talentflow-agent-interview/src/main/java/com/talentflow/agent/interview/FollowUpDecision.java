package com.talentflow.agent.interview;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FollowUpDecision(
        @JsonProperty("needsFollowUp")    boolean needsFollowUp,
        @JsonProperty("followUpQuestion") String followUpQuestion
) {}

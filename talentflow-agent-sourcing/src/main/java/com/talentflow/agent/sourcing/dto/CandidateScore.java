package com.talentflow.agent.sourcing.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record CandidateScore(
        @JsonProperty("score")         double matchScore,
        @JsonProperty("reasoning")     String reasoning,
        @JsonProperty("matchedSkills") List<String> matchedSkills,
        @JsonProperty("gaps")          List<String> gaps
) {}

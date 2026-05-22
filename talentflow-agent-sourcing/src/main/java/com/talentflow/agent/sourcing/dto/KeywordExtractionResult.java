package com.talentflow.agent.sourcing.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record KeywordExtractionResult(
        @JsonProperty("primarySkills")   List<String> primarySkills,
        @JsonProperty("secondarySkills") List<String> secondarySkills,
        @JsonProperty("experienceYears") int experienceYears,
        @JsonProperty("roleType")        String roleType,
        @JsonProperty("searchKeywords")  List<String> searchKeywords,
        @JsonProperty("mustHave")        List<String> mustHave,
        @JsonProperty("niceToHave")      List<String> niceToHave
) {}

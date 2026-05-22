package com.talentflow.agent.sourcing.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
public record RawCandidate(
        String fullName,
        String email,
        String phone,
        String linkedinUrl,
        String githubUrl,
        String currentRole,
        Integer yearsExp,
        List<String> skills,
        String sourcePlatform,
        Map<String, Object> rawProfile
) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public String toJsonString() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (JsonProcessingException e) {
            log.warn("[RawCandidate] Failed to serialize candidate to JSON: {}", e.getMessage());
            return "{\"fullName\":\"" + (fullName != null ? fullName : "") + "\"}";
        }
    }

    public List<String> skills() {
        return skills != null ? skills : Collections.emptyList();
    }

    public Map<String, Object> rawProfile() {
        return rawProfile != null ? rawProfile : Collections.emptyMap();
    }
}

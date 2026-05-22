package com.talentflow.agent.sourcing.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentflow.agent.sourcing.dto.KeywordExtractionResult;
import com.talentflow.agent.sourcing.dto.RawCandidate;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@Slf4j
@RequiredArgsConstructor
public class StackOverflowSearchTool {

    @Value("${stackoverflow.api.key:}")
    private String apiKey;

    private final ObjectMapper objectMapper;
    private static final String SO_API_URL = "https://api.stackexchange.com/2.3";

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    @CircuitBreaker(name = "platformSearch", fallbackMethod = "searchFallback")
    public List<RawCandidate> search(KeywordExtractionResult keywords) {
        log.info("[StackOverflowSearchTool] Searching Stack Overflow for tags: {}", keywords.primarySkills());

        String tags = buildTagsQuery(keywords);
        List<RawCandidate> candidates = new ArrayList<>();

        try {
            RestClient restClient = RestClient.builder()
                    .baseUrl(SO_API_URL)
                    .defaultHeader("Accept", "application/json")
                    .build();

            var uriBuilder = restClient.get()
                    .uri(uriBuilder2 -> {
                        var builder = uriBuilder2
                                .path("/users")
                                .queryParam("site", "stackoverflow")
                                .queryParam("pagesize", "10")
                                .queryParam("order", "desc")
                                .queryParam("sort", "reputation")
                                .queryParam("filter", "!9_bDE(fI5");

                        if (tags != null && !tags.isBlank()) {
                            builder = builder.queryParam("tagged", tags);
                        }
                        if (apiKey != null && !apiKey.isBlank()) {
                            builder = builder.queryParam("key", apiKey);
                        }
                        return builder.build();
                    });

            String response = uriBuilder.retrieve().body(String.class);

            if (response == null) {
                log.warn("[StackOverflowSearchTool] Empty response from Stack Exchange API");
                return Collections.emptyList();
            }

            JsonNode root  = objectMapper.readTree(response);
            JsonNode items = root.path("items");

            for (JsonNode user : items) {
                try {
                    RawCandidate candidate = mapStackOverflowUser(user, keywords);
                    candidates.add(candidate);
                } catch (Exception e) {
                    log.debug("[StackOverflowSearchTool] Failed to map SO user: {}", e.getMessage());
                }
            }

            log.info("[StackOverflowSearchTool] Found {} candidates from Stack Overflow", candidates.size());

        } catch (Exception e) {
            log.error("[StackOverflowSearchTool] Stack Overflow search failed: {}", e.getMessage());
            throw new RuntimeException("Stack Overflow search failed", e);
        }

        return candidates;
    }

    public List<RawCandidate> searchFallback(KeywordExtractionResult keywords, Exception ex) {
        log.warn("[StackOverflowSearchTool] Fallback triggered due to: {}", ex.getMessage());
        return Collections.emptyList();
    }

    private String buildTagsQuery(KeywordExtractionResult keywords) {
        if (keywords.primarySkills() == null || keywords.primarySkills().isEmpty()) {
            return null;
        }
        // Stack Exchange API accepts semicolon-separated tags
        return keywords.primarySkills().stream()
                .limit(3)
                .map(String::toLowerCase)
                .map(s -> s.replace(" ", "-"))
                .collect(Collectors.joining(";"));
    }

    private RawCandidate mapStackOverflowUser(JsonNode user, KeywordExtractionResult keywords) {
        String displayName = user.path("display_name").asText("Unknown");
        int reputation     = user.path("reputation").asInt(0);
        String profileUrl  = user.path("link").asText("");
        String location    = user.path("location").asText("");
        String websiteUrl  = user.path("website_url").asText(null);

        // Estimate experience from reputation tier
        int estimatedYears;
        if (reputation >= 50000) {
            estimatedYears = 10;
        } else if (reputation >= 20000) {
            estimatedYears = 8;
        } else if (reputation >= 5000) {
            estimatedYears = 5;
        } else if (reputation >= 1000) {
            estimatedYears = 3;
        } else {
            estimatedYears = 1;
        }

        List<String> skills = keywords.primarySkills() != null
                ? new ArrayList<>(keywords.primarySkills())
                : new ArrayList<>();

        Map<String, Object> rawProfile = Map.of(
                "source", "stackoverflow",
                "reputation", reputation,
                "profile_url", profileUrl,
                "location", location != null ? location : ""
        );

        String githubUrl = websiteUrl != null && websiteUrl.contains("github.com") ? websiteUrl : null;

        return new RawCandidate(
                displayName,
                displayName.toLowerCase().replace(" ", ".") + "@so.user",
                null,
                null,
                githubUrl,
                keywords.roleType() != null ? keywords.roleType() : "Software Developer",
                estimatedYears,
                skills,
                "stackoverflow",
                rawProfile
        );
    }
}

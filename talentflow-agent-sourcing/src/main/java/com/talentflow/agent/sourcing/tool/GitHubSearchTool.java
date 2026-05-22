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
public class GitHubSearchTool {

    @Value("${github.api.token}")
    private String token;

    private final ObjectMapper objectMapper;
    private static final String GITHUB_API_URL = "https://api.github.com/search/users";

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    @CircuitBreaker(name = "platformSearch", fallbackMethod = "searchFallback")
    public List<RawCandidate> search(KeywordExtractionResult keywords) {
        log.info("[GitHubSearchTool] Searching GitHub for keywords: {}", keywords.searchKeywords());

        String query = buildQuery(keywords);
        List<RawCandidate> candidates = new ArrayList<>();

        try {
            RestClient restClient = RestClient.builder()
                    .baseUrl(GITHUB_API_URL)
                    .defaultHeader("Authorization", "Bearer " + token)
                    .defaultHeader("Accept", "application/vnd.github.v3+json")
                    .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                    .build();

            String response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .queryParam("q", query)
                            .queryParam("per_page", "10")
                            .queryParam("sort", "repositories")
                            .build())
                    .retrieve()
                    .body(String.class);

            if (response == null) {
                log.warn("[GitHubSearchTool] Empty response from GitHub API");
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(response);
            JsonNode items = root.path("items");

            for (JsonNode item : items) {
                try {
                    RawCandidate candidate = mapGitHubUser(item, keywords);
                    candidates.add(candidate);
                } catch (Exception e) {
                    log.debug("[GitHubSearchTool] Failed to map GitHub user: {}", e.getMessage());
                }
            }

            log.info("[GitHubSearchTool] Found {} candidates from GitHub", candidates.size());
        } catch (Exception e) {
            log.error("[GitHubSearchTool] GitHub search failed: {}", e.getMessage());
            throw new RuntimeException("GitHub search failed", e);
        }

        return candidates;
    }

    public List<RawCandidate> searchFallback(KeywordExtractionResult keywords, Exception ex) {
        log.warn("[GitHubSearchTool] Fallback triggered due to: {}", ex.getMessage());
        return Collections.emptyList();
    }

    private String buildQuery(KeywordExtractionResult keywords) {
        List<String> parts = new ArrayList<>();
        if (keywords.searchKeywords() != null && !keywords.searchKeywords().isEmpty()) {
            parts.addAll(keywords.searchKeywords().stream().limit(3).collect(Collectors.toList()));
        }
        if (keywords.primarySkills() != null && !keywords.primarySkills().isEmpty()) {
            String skill = keywords.primarySkills().get(0).toLowerCase();
            parts.add("language:" + skill);
        }
        parts.add("type:user");
        return String.join(" ", parts);
    }

    private RawCandidate mapGitHubUser(JsonNode user, KeywordExtractionResult keywords) {
        String login = user.path("login").asText("");
        String htmlUrl = user.path("html_url").asText("");
        String avatarUrl = user.path("avatar_url").asText("");

        // Infer skills from keywords since GitHub search users API returns limited profile info
        List<String> inferredSkills = keywords.primarySkills() != null
                ? new ArrayList<>(keywords.primarySkills())
                : new ArrayList<>();

        Map<String, Object> rawProfile = Map.of(
                "github_login", login,
                "avatar_url", avatarUrl,
                "github_url", htmlUrl,
                "source", "github"
        );

        return new RawCandidate(
                login,
                login.toLowerCase() + "@github.user",
                null,
                null,
                htmlUrl,
                keywords.roleType() != null ? keywords.roleType() : "Software Engineer",
                keywords.experienceYears(),
                inferredSkills,
                "github",
                rawProfile
        );
    }
}

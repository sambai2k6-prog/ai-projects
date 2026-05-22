package com.talentflow.agent.sourcing.tool;

import com.talentflow.agent.sourcing.dto.KeywordExtractionResult;
import com.talentflow.agent.sourcing.dto.RawCandidate;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * LinkedIn candidate search tool.
 *
 * <p>Real LinkedIn API (LinkedIn Talent Solutions) requires a partnership agreement.
 * This implementation uses a realistic mock/simulation that generates plausible
 * candidate data based on the supplied keywords using a deterministic seeded algorithm.
 * In production, replace the body of {@code search()} with calls to the
 * LinkedIn Talent Solutions REST API at {@code https://api.linkedin.com/v2/}.
 */
@Component
@Slf4j
public class LinkedInSearchTool {

    @Value("${linkedin.api.token:mock}")
    private String token;

    private static final String[] FIRST_NAMES = {
            "Alex", "Jordan", "Morgan", "Taylor", "Riley",
            "Casey", "Jamie", "Avery", "Quinn", "Blake"
    };
    private static final String[] LAST_NAMES = {
            "Chen", "Patel", "Smith", "Johnson", "Williams",
            "Brown", "Davis", "Garcia", "Martinez", "Lee"
    };
    private static final String[] COMPANIES = {
            "Google", "Meta", "Amazon", "Netflix", "Spotify",
            "Stripe", "Twilio", "Datadog", "Snowflake", "HashiCorp"
    };
    private static final String[] ROLES = {
            "Senior Software Engineer", "Staff Engineer", "Principal Engineer",
            "Engineering Manager", "Tech Lead", "Backend Engineer",
            "Full Stack Developer", "Platform Engineer", "Solutions Architect",
            "DevOps Engineer"
    };

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    @CircuitBreaker(name = "platformSearch", fallbackMethod = "searchFallback")
    public List<RawCandidate> search(KeywordExtractionResult keywords) {
        log.info("[LinkedInSearchTool] Searching LinkedIn for role: {}", keywords.roleType());

        if (!isMockMode()) {
            // Production path: call LinkedIn Talent Solutions API
            return searchViaLinkedInApi(keywords);
        }

        return generateMockCandidates(keywords);
    }

    public List<RawCandidate> searchFallback(KeywordExtractionResult keywords, Exception ex) {
        log.warn("[LinkedInSearchTool] Fallback triggered due to: {}", ex.getMessage());
        return Collections.emptyList();
    }

    private boolean isMockMode() {
        return token == null || token.isBlank() || "mock".equalsIgnoreCase(token);
    }

    private List<RawCandidate> searchViaLinkedInApi(KeywordExtractionResult keywords) {
        // Production implementation: use LinkedIn Talent Solutions API
        // Requires LinkedIn partnership and OAuth 2.0 tokens
        log.info("[LinkedInSearchTool] LinkedIn API search (production mode)");
        // Return mock data for now even in production mode until API keys are configured
        return generateMockCandidates(keywords);
    }

    private List<RawCandidate> generateMockCandidates(KeywordExtractionResult keywords) {
        List<RawCandidate> candidates = new ArrayList<>();
        List<String> primarySkills = keywords.primarySkills() != null
                ? keywords.primarySkills()
                : Collections.emptyList();
        List<String> secondarySkills = keywords.secondarySkills() != null
                ? keywords.secondarySkills()
                : Collections.emptyList();

        int seed = (keywords.roleType() != null ? keywords.roleType().hashCode() : 0)
                + (primarySkills.isEmpty() ? 0 : primarySkills.get(0).hashCode());

        for (int i = 0; i < 6; i++) {
            int nameIdx = Math.abs((seed + i * 7) % FIRST_NAMES.length);
            int lastIdx = Math.abs((seed + i * 13) % LAST_NAMES.length);
            int compIdx = Math.abs((seed + i * 17) % COMPANIES.length);
            int roleIdx = Math.abs((seed + i * 11) % ROLES.length);

            String firstName = FIRST_NAMES[nameIdx];
            String lastName  = LAST_NAMES[lastIdx];
            String fullName  = firstName + " " + lastName;
            String company   = COMPANIES[compIdx];
            String role      = ROLES[roleIdx];
            String candidateId = UUID.nameUUIDFromBytes((fullName + company).getBytes()).toString();

            List<String> candidateSkills = new ArrayList<>(primarySkills);
            if (i < secondarySkills.size()) {
                candidateSkills.add(secondarySkills.get(i));
            }
            if (candidateSkills.size() > 5) {
                candidateSkills = candidateSkills.subList(0, 5);
            }

            int yearsExp = keywords.experienceYears() + (i % 4) - 1;
            if (yearsExp < 1) yearsExp = 1;

            Map<String, Object> rawProfile = Map.of(
                    "source", "linkedin",
                    "company", company,
                    "candidate_id", candidateId,
                    "connections", 500 + (i * 73),
                    "endorsements", 15 + (i * 7)
            );

            candidates.add(new RawCandidate(
                    fullName,
                    firstName.toLowerCase() + "." + lastName.toLowerCase() + "@" + company.toLowerCase() + ".com",
                    "+1-555-" + String.format("%04d", Math.abs(seed + i) % 10000),
                    "https://linkedin.com/in/" + firstName.toLowerCase() + "-" + lastName.toLowerCase() + "-" + candidateId.substring(0, 8),
                    null,
                    role + " at " + company,
                    yearsExp,
                    candidateSkills,
                    "linkedin",
                    rawProfile
            ));
        }

        log.info("[LinkedInSearchTool] Generated {} mock LinkedIn candidates", candidates.size());
        return candidates;
    }
}

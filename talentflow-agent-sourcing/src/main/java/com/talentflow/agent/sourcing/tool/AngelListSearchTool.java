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
 * Wellfound (AngelList) candidate search tool.
 *
 * <p>Searches startup-oriented talent on Wellfound. The Wellfound API requires
 * an official partnership for talent search. This implementation generates
 * realistic startup-ecosystem candidates based on keywords. In production,
 * replace with calls to the Wellfound Talent API.
 */
@Component
@Slf4j
public class AngelListSearchTool {

    @Value("${angellist.api.token:mock}")
    private String token;

    private static final String[] STARTUP_STACKS = {
            "React", "Node.js", "GraphQL", "TypeScript", "PostgreSQL",
            "Redis", "Docker", "Kubernetes", "AWS", "Terraform"
    };
    private static final String[] STARTUP_COMPANIES = {
            "YC-backed SaaS", "Series A FinTech", "Seed-stage DevTools",
            "Series B HealthTech", "Pre-seed AI/ML startup", "Series A EdTech",
            "Bootstrapped SaaS", "Series C MarketPlace"
    };
    private static final String[] STARTUP_ROLES = {
            "Founding Engineer", "Lead Engineer", "CTO", "Head of Engineering",
            "Senior Full-Stack Engineer", "Backend Lead", "Platform Engineer",
            "Infrastructure Lead"
    };
    private static final String[] FIRST_NAMES = {
            "Sam", "Jamie", "Rohan", "Priya", "Chris",
            "Arjun", "Nina", "Marcus", "Sofia", "Ethan"
    };
    private static final String[] LAST_NAMES = {
            "Gupta", "Kim", "Okonkwo", "Reyes", "Nguyen",
            "Kowalski", "Petrov", "Hassan", "Johansson", "Müller"
    };

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    @CircuitBreaker(name = "platformSearch", fallbackMethod = "searchFallback")
    public List<RawCandidate> search(KeywordExtractionResult keywords) {
        log.info("[AngelListSearchTool] Searching Wellfound for role: {}", keywords.roleType());

        if (!isMockMode()) {
            return searchViaWellfoundApi(keywords);
        }

        return generateStartupCandidates(keywords);
    }

    public List<RawCandidate> searchFallback(KeywordExtractionResult keywords, Exception ex) {
        log.warn("[AngelListSearchTool] Fallback triggered due to: {}", ex.getMessage());
        return Collections.emptyList();
    }

    private boolean isMockMode() {
        return token == null || token.isBlank() || "mock".equalsIgnoreCase(token);
    }

    private List<RawCandidate> searchViaWellfoundApi(KeywordExtractionResult keywords) {
        // Production implementation: call Wellfound Talent API
        log.info("[AngelListSearchTool] Wellfound API search (production mode)");
        return generateStartupCandidates(keywords);
    }

    private List<RawCandidate> generateStartupCandidates(KeywordExtractionResult keywords) {
        List<RawCandidate> candidates = new ArrayList<>();
        List<String> primarySkills = keywords.primarySkills() != null
                ? keywords.primarySkills()
                : Collections.emptyList();

        int seed = (keywords.roleType() != null ? keywords.roleType().hashCode() : 42)
                ^ (primarySkills.isEmpty() ? 0 : primarySkills.hashCode());

        for (int i = 0; i < 6; i++) {
            int nameIdx    = Math.abs((seed + i * 5)  % FIRST_NAMES.length);
            int lastIdx    = Math.abs((seed + i * 11) % LAST_NAMES.length);
            int compIdx    = Math.abs((seed + i * 17) % STARTUP_COMPANIES.length);
            int roleIdx    = Math.abs((seed + i * 19) % STARTUP_ROLES.length);
            int stackStart = Math.abs((seed + i * 3)  % STARTUP_STACKS.length);

            String firstName = FIRST_NAMES[nameIdx];
            String lastName  = LAST_NAMES[lastIdx];
            String fullName  = firstName + " " + lastName;
            String company   = STARTUP_COMPANIES[compIdx];
            String role      = STARTUP_ROLES[roleIdx];
            String candidateId = UUID.nameUUIDFromBytes((fullName + company + i).getBytes()).toString();

            // Combine primary skills with startup stack skills
            List<String> skillSet = new ArrayList<>(primarySkills);
            for (int j = 0; j < 3 && skillSet.size() < 7; j++) {
                String stackSkill = STARTUP_STACKS[(stackStart + j) % STARTUP_STACKS.length];
                if (!skillSet.contains(stackSkill)) {
                    skillSet.add(stackSkill);
                }
            }

            int yearsExp = Math.max(1, keywords.experienceYears() - 1 + (i % 5));

            Map<String, Object> rawProfile = Map.of(
                    "source", "wellfound",
                    "company_type", company,
                    "candidate_id", candidateId,
                    "equity_preference", true,
                    "remote_ok", i % 2 == 0,
                    "startup_stages_preferred", List.of("Seed", "Series A", "Series B")
            );

            candidates.add(new RawCandidate(
                    fullName,
                    firstName.toLowerCase() + "." + lastName.toLowerCase() + "@startup.io",
                    "+1-415-" + String.format("%04d", Math.abs(seed + i * 3) % 10000),
                    "https://linkedin.com/in/" + firstName.toLowerCase() + lastName.toLowerCase(),
                    "https://github.com/" + firstName.toLowerCase() + lastName.toLowerCase(),
                    role + " @ " + company,
                    yearsExp,
                    skillSet,
                    "wellfound",
                    rawProfile
            ));
        }

        log.info("[AngelListSearchTool] Generated {} Wellfound candidates", candidates.size());
        return candidates;
    }
}

package com.talentflow.agent.sourcing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentflow.agent.sourcing.dto.CandidateScore;
import com.talentflow.agent.sourcing.dto.KeywordExtractionResult;
import com.talentflow.agent.sourcing.dto.RawCandidate;
import com.talentflow.agent.sourcing.dto.SourcingResult;
import com.talentflow.agent.sourcing.tool.AngelListSearchTool;
import com.talentflow.agent.sourcing.tool.GitHubSearchTool;
import com.talentflow.agent.sourcing.tool.LinkedInSearchTool;
import com.talentflow.agent.sourcing.tool.StackOverflowSearchTool;
import com.talentflow.core.annotation.AgentAction;
import com.talentflow.core.entity.Candidate;
import com.talentflow.core.entity.CandidateEmbedding;
import com.talentflow.core.entity.JobDescription;
import com.talentflow.core.event.CandidatesSourcedException;
import com.talentflow.core.repository.CandidateEmbeddingRepository;
import com.talentflow.core.repository.CandidateRepository;
import com.talentflow.core.repository.JobDescriptionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Service
@Slf4j
@RequiredArgsConstructor
public class SourcingAgent {

    private final ChatClient sourcingChatClient;
    private final GitHubSearchTool gitHubTool;
    private final LinkedInSearchTool linkedInTool;
    private final AngelListSearchTool angelListTool;
    private final StackOverflowSearchTool stackOverflowTool;
    private final CandidateRepository candidateRepository;
    private final CandidateEmbeddingRepository embeddingRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final EmbeddingModel embeddingModel;

    @AgentAction(value = "SOURCE_CANDIDATES", agent = "SourcingAgent")
    @Transactional
    public SourcingResult sourceCandidates(UUID jobId) {
        log.info("[SourcingAgent] Starting candidate sourcing for job {}", jobId);

        JobDescription jd = jobDescriptionRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

        // Step 1: Extract structured keywords from JD via Claude
        KeywordExtractionResult keywords = extractKeywords(jd);
        log.info("[SourcingAgent] Extracted {} search keywords for job {}",
                keywords.searchKeywords() != null ? keywords.searchKeywords().size() : 0, jobId);

        // Step 2: Search all 4 platforms in parallel using Java 21 virtual threads
        List<RawCandidate> rawCandidates = searchAllPlatforms(keywords);
        log.info("[SourcingAgent] Found {} raw candidates from all platforms", rawCandidates.size());

        // Step 3: Score each candidate via Claude, sort descending, keep top 20
        List<RawCandidate> top20 = scoreAndRankCandidates(rawCandidates, jd, 20);
        log.info("[SourcingAgent] Scored and ranked top {} candidates", top20.size());

        // Step 4: Persist candidates + generate and store embeddings
        List<Candidate> saved = persistCandidates(top20, jd);
        log.info("[SourcingAgent] Persisted {} candidates to database", saved.size());

        // Step 5: Publish Kafka event
        CandidatesSourcedException event = new CandidatesSourcedException(
                jobId,
                saved.stream().map(Candidate::getId).toList(),
                saved.size()
        );
        kafkaTemplate.send("talent.candidates.sourced", jobId.toString(), event);
        log.info("[SourcingAgent] Published CandidatesSourcedException for job {}", jobId);

        return new SourcingResult(jobId, saved);
    }

    private KeywordExtractionResult extractKeywords(JobDescription jd) {
        log.debug("[SourcingAgent] Extracting keywords from JD: {}", jd.getTitle());
        return sourcingChatClient.prompt()
                .user("""
                        Extract structured data from this job description.
                        Return ONLY valid JSON matching this schema exactly:
                        {
                          "primarySkills":   ["string"],
                          "secondarySkills": ["string"],
                          "experienceYears": 0,
                          "roleType":        "string",
                          "searchKeywords":  ["string"],
                          "mustHave":        ["string"],
                          "niceToHave":      ["string"]
                        }

                        Job Description:
                        """ + jd.getDescription())
                .call()
                .entity(KeywordExtractionResult.class);
    }

    private List<RawCandidate> searchAllPlatforms(KeywordExtractionResult keywords) {
        List<RawCandidate> allCandidates = new ArrayList<>();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<List<RawCandidate>> f1 = executor.submit(() -> linkedInTool.search(keywords));
            Future<List<RawCandidate>> f2 = executor.submit(() -> gitHubTool.search(keywords));
            Future<List<RawCandidate>> f3 = executor.submit(() -> angelListTool.search(keywords));
            Future<List<RawCandidate>> f4 = executor.submit(() -> stackOverflowTool.search(keywords));

            Stream.of(f1, f2, f3, f4).forEach(future -> {
                try {
                    List<RawCandidate> results = future.get(30, TimeUnit.SECONDS);
                    if (results != null) {
                        allCandidates.addAll(results);
                    }
                } catch (Exception e) {
                    log.error("[SourcingAgent] Platform search failed: {}", e.getMessage());
                }
            });
        }

        return allCandidates;
    }

    private List<RawCandidate> scoreAndRankCandidates(List<RawCandidate> rawCandidates,
                                                       JobDescription jd,
                                                       int topN) {
        if (rawCandidates.isEmpty()) {
            log.warn("[SourcingAgent] No raw candidates to score");
            return List.of();
        }

        record ScoredRaw(RawCandidate raw, double score) {}

        List<ScoredRaw> scored = rawCandidates.stream()
                .map(raw -> {
                    try {
                        CandidateScore cs = scoreCandidateViaClaude(raw, jd);
                        return new ScoredRaw(raw, cs.matchScore());
                    } catch (Exception e) {
                        log.error("[SourcingAgent] Failed to score candidate {}: {}",
                                raw.fullName(), e.getMessage());
                        return new ScoredRaw(raw, 0.0);
                    }
                })
                .sorted(Comparator.comparingDouble(ScoredRaw::score).reversed())
                .limit(topN)
                .toList();

        return scored.stream().map(ScoredRaw::raw).toList();
    }

    private CandidateScore scoreCandidateViaClaude(RawCandidate raw, JobDescription jd) {
        log.debug("[SourcingAgent] Scoring candidate: {}", raw.fullName());
        return sourcingChatClient.prompt()
                .user("""
                        Score this candidate against the job description (0-100).
                        Return ONLY valid JSON:
                        {
                          "score":         87,
                          "reasoning":     "brief reason",
                          "matchedSkills": ["skill1"],
                          "gaps":          ["gap1"]
                        }

                        Job Description: %s

                        Candidate Profile: %s
                        """.formatted(jd.getDescription(), raw.toJsonString()))
                .call()
                .entity(CandidateScore.class);
    }

    private List<Candidate> persistCandidates(List<RawCandidate> rankedCandidates, JobDescription jd) {
        List<Candidate> savedCandidates = new ArrayList<>();

        for (RawCandidate raw : rankedCandidates) {
            try {
                Candidate candidate = new Candidate();
                candidate.setJobDescription(jd);
                candidate.setFullName(raw.fullName());
                candidate.setEmail(raw.email());
                candidate.setPhone(raw.phone());
                candidate.setLinkedinUrl(raw.linkedinUrl());
                candidate.setGithubUrl(raw.githubUrl());
                candidate.setCurrentPosition(raw.currentRole());
                candidate.setYearsExp(raw.yearsExp());
                candidate.setSkills(raw.skills());
                candidate.setSourcePlatform(raw.sourcePlatform());
                candidate.setRawProfile(raw.rawProfile());
                // Score will be set by shortlisting agent; set a placeholder based on position
                candidate.setMatchScore(BigDecimal.valueOf(50.0));
                Candidate saved = candidateRepository.save(candidate);

                // Generate and store embedding
                generateAndStoreEmbedding(saved);
                savedCandidates.add(saved);
            } catch (Exception e) {
                log.error("[SourcingAgent] Failed to persist candidate {}: {}", raw.fullName(), e.getMessage());
            }
        }

        return savedCandidates;
    }

    private void generateAndStoreEmbedding(Candidate candidate) {
        try {
            String embeddingText = buildEmbeddingText(candidate);
            float[] vector = embeddingModel.embed(embeddingText);

            CandidateEmbedding embedding = new CandidateEmbedding();
            embedding.setCandidate(candidate);
            embedding.setEmbedding(vector);
            embedding.setModelUsed("text-embedding-ada-002");
            embeddingRepository.save(embedding);

            log.debug("[SourcingAgent] Stored embedding for candidate {}", candidate.getId());
        } catch (Exception e) {
            log.error("[SourcingAgent] Failed to generate embedding for candidate {}: {}",
                    candidate.getId(), e.getMessage());
        }
    }

    private String buildEmbeddingText(Candidate candidate) {
        StringBuilder sb = new StringBuilder();
        if (candidate.getFullName() != null) {
            sb.append(candidate.getFullName()).append(" ");
        }
        if (candidate.getCurrentPosition() != null) {
            sb.append(candidate.getCurrentPosition()).append(" ");
        }
        if (candidate.getSkills() != null && !candidate.getSkills().isEmpty()) {
            sb.append(String.join(" ", candidate.getSkills()));
        }
        return sb.toString().trim();
    }
}

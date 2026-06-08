package com.talentflow.agent.shortlist;

import com.talentflow.core.annotation.AgentAction;
import com.talentflow.core.entity.BenchmarkProfile;
import com.talentflow.core.entity.Candidate;
import com.talentflow.core.entity.CandidateEmbedding;
import com.talentflow.core.entity.JobDescription;
import com.talentflow.core.entity.Shortlist;
import com.talentflow.core.event.CandidatesShortlistedException;
import com.talentflow.core.repository.BenchmarkProfileRepository;
import com.talentflow.core.repository.CandidateEmbeddingRepository;
import com.talentflow.core.repository.CandidateRepository;
import com.talentflow.core.repository.JobDescriptionRepository;
import com.talentflow.core.repository.ShortlistRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ShortlistingAgent {

    private final EmbeddingModel embeddingModel;
    private final CandidateRepository candidateRepository;
    private final CandidateEmbeddingRepository embeddingRepository;
    private final ShortlistRepository shortlistRepository;
    private final BenchmarkProfileRepository benchmarkProfileRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @AgentAction(value = "SHORTLIST_CANDIDATES", agent = "ShortlistingAgent")
    @Transactional
    public ShortlistResult shortlistCandidates(UUID jobId) {
        log.info("[ShortlistingAgent] Starting shortlisting for job {}", jobId);

        // Load candidates ordered by match score descending (top 20 from sourcing)
        List<Candidate> candidates = candidateRepository
                .findByJobDescriptionIdOrderByMatchScoreDesc(jobId);

        if (candidates.isEmpty()) {
            log.warn("[ShortlistingAgent] No candidates found for job {}", jobId);
            return new ShortlistResult(jobId, Collections.emptyList());
        }

        log.info("[ShortlistingAgent] Loaded {} candidates for job {}", candidates.size(), jobId);

        // Load benchmark profiles
        List<BenchmarkProfile> benchmarks = benchmarkProfileRepository.findByJobDescriptionId(jobId);

        if (benchmarks.isEmpty()) {
            log.info("[ShortlistingAgent] No benchmark profiles found for job {}; generating from JD", jobId);
            benchmarks = generateDefaultBenchmarks(jobId);
        }

        log.info("[ShortlistingAgent] Using {} benchmark profiles", benchmarks.size());

        // Compute shortlist scores for each candidate
        List<BenchmarkProfile> finalBenchmarks = benchmarks;
        List<ShortlistScore> scores = candidates.stream()
                .map(candidate -> computeScore(candidate, finalBenchmarks))
                .sorted(Comparator.comparingDouble(ShortlistScore::finalScore).reversed())
                .toList();

        // Persist top 5 shortlisted candidates
        List<Shortlist> shortlisted = new ArrayList<>();
        int limit = Math.min(5, scores.size());
        for (int i = 0; i < limit; i++) {
            ShortlistScore score = scores.get(i);
            Shortlist entry = new Shortlist();
            entry.setJobDescription(score.candidate().getJobDescription());
            entry.setCandidate(score.candidate());
            entry.setSimilarityScore(BigDecimal.valueOf(score.similarityScore()));
            entry.setSkillsScore(BigDecimal.valueOf(score.skillsScore()));
            entry.setFinalScore(BigDecimal.valueOf(score.finalScore()));
            entry.setRankPosition(i + 1);
            shortlisted.add(shortlistRepository.save(entry));
            log.info("[ShortlistingAgent] Shortlisted rank {}: {} (score={})",
                    i + 1, score.candidate().getFullName(), String.format("%.2f", score.finalScore()));
        }

        // Publish Kafka event
        CandidatesShortlistedException event = new CandidatesShortlistedException(
                jobId,
                shortlisted.stream().map(s -> s.getCandidate().getId()).toList()
        );
        kafkaTemplate.send("talent.candidates.shortlisted", jobId.toString(), event);
        log.info("[ShortlistingAgent] Published CandidatesShortlistedException for job {}", jobId);

        return new ShortlistResult(jobId, shortlisted);
    }

    private ShortlistScore computeScore(Candidate candidate, List<BenchmarkProfile> benchmarks) {
        // Retrieve stored candidate embedding or generate on demand
        float[] candidateEmbedding = embeddingRepository
                .findByCandidateId(candidate.getId())
                .map(CandidateEmbedding::getEmbedding)
                .orElseGet(() -> generateEmbedding(buildCandidateText(candidate)));

        // Compute maximum cosine similarity against all benchmark profiles
        double maxSimilarity = benchmarks.stream()
                .filter(b -> b.getEmbedding() != null && b.getEmbedding().length > 0)
                .mapToDouble(b -> cosineSimilarity(candidateEmbedding, b.getEmbedding()))
                .max()
                .orElse(0.0);

        double skillsScore = computeSkillsOverlap(candidate, benchmarks);

        // Weighted: 60% cosine similarity + 40% skills overlap
        double finalScore = (maxSimilarity * 0.60) + (skillsScore * 0.40);

        log.debug("[ShortlistingAgent] Candidate {} — similarity={}, skills={}, final={}",
                candidate.getFullName(),
                String.format("%.4f", maxSimilarity),
                String.format("%.4f", skillsScore),
                String.format("%.4f", finalScore));

        return new ShortlistScore(candidate, maxSimilarity, skillsScore, finalScore);
    }

    private double computeSkillsOverlap(Candidate candidate, List<BenchmarkProfile> benchmarks) {
        Set<String> benchmarkSkills = benchmarks.stream()
                .filter(b -> b.getSkills() != null)
                .flatMap(b -> b.getSkills().stream())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        if (benchmarkSkills.isEmpty()) {
            return 0.0;
        }

        Set<String> candidateSkills = Optional.ofNullable(candidate.getSkills())
                .orElse(Collections.emptyList())
                .stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        long intersection = candidateSkills.stream()
                .filter(benchmarkSkills::contains)
                .count();

        return (double) intersection / benchmarkSkills.size();
    }

    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || b.length == 0) {
            return 0.0;
        }
        int len = Math.min(a.length, b.length);
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < len; i++) {
            dot   += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom == 0.0 ? 0.0 : dot / denom;
    }

    private float[] generateEmbedding(String text) {
        log.debug("[ShortlistingAgent] Generating embedding for text of length {}", text.length());
        return embeddingModel.embed(text);
    }

    private String buildCandidateText(Candidate candidate) {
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

    /**
     * Generates a default benchmark by embedding the job description text itself
     * when no explicit benchmark profiles exist.
     */
    private List<BenchmarkProfile> generateDefaultBenchmarks(UUID jobId) {
        JobDescription jd = jobDescriptionRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

        float[] jdEmbedding = generateEmbedding(jd.getTitle() + " " + jd.getDescription());

        BenchmarkProfile defaultProfile = new BenchmarkProfile();
        defaultProfile.setJobDescription(jd);
        defaultProfile.setName("Default JD Benchmark");
        defaultProfile.setEmbedding(jdEmbedding);
        defaultProfile.setSkills(jd.getRequiredSkills() != null ? jd.getRequiredSkills() : Collections.emptyList());
        defaultProfile.setNotes("Auto-generated benchmark from job description");

        // We do NOT persist this benchmark — it's ephemeral for this run
        log.info("[ShortlistingAgent] Generated ephemeral default benchmark for job {}", jobId);
        return List.of(defaultProfile);
    }
}

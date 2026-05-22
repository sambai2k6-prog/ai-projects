# AGENT_SHORTLISTING.md — Agent 2: Shortlisting

> **Load this file when:** implementing the shortlisting agent.
> **Depends on:** `docs/ENTITIES.md` (Candidate, BenchmarkProfile, Shortlist)
> Package: `com.talentflow.agent.shortlist`

---

## RESPONSIBILITY

Loads all 20 sourced candidates + 3 benchmark profiles, computes cosine
similarity between each candidate and each benchmark via pgvector, applies
weighted scoring (60% similarity + 40% skills overlap), and persists the top 5.

---

## MAIN AGENT CLASS

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class ShortlistingAgent {

    private final EmbeddingClient embeddingClient;
    private final CandidateRepository candidateRepo;
    private final CandidateEmbeddingRepository embeddingRepo;
    private final ShortlistRepository shortlistRepo;
    private final BenchmarkProfileRepository benchmarkRepo;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @AgentAction(value = "SHORTLIST_CANDIDATES", agent = "ShortlistingAgent")
    @Transactional
    public ShortlistResult shortlistCandidates(UUID jobId) {

        List<Candidate> candidates = candidateRepo
            .findByJobDescriptionIdOrderByMatchScoreDesc(jobId);
        List<BenchmarkProfile> benchmarks = benchmarkRepo.findByJobDescriptionId(jobId);

        if (benchmarks.isEmpty()) {
            throw new IllegalStateException("No benchmark profiles for job " + jobId);
        }

        // Score all candidates
        List<ShortlistScore> scores = candidates.stream()
            .map(c -> computeScore(c, benchmarks))
            .sorted(Comparator.comparingDouble(ShortlistScore::finalScore).reversed())
            .toList();

        // Persist top 5
        List<Shortlist> shortlisted = new ArrayList<>();
        for (int i = 0; i < Math.min(5, scores.size()); i++) {
            ShortlistScore s = scores.get(i);
            Shortlist entry = new Shortlist();
            entry.setJobDescription(s.candidate().getJobDescription());
            entry.setCandidate(s.candidate());
            entry.setSimilarityScore(BigDecimal.valueOf(s.similarityScore()));
            entry.setSkillsScore(BigDecimal.valueOf(s.skillsScore()));
            entry.setFinalScore(BigDecimal.valueOf(s.finalScore()));
            entry.setRankPosition(i + 1);
            shortlisted.add(shortlistRepo.save(entry));
        }

        kafkaTemplate.send("talent.candidates.shortlisted",
            new CandidatesShortlistedException(jobId,
                shortlisted.stream().map(s -> s.getCandidate().getId()).toList()));

        return new ShortlistResult(jobId, shortlisted);
    }

    private ShortlistScore computeScore(Candidate candidate,
                                          List<BenchmarkProfile> benchmarks) {

        float[] candidateEmbedding = embeddingRepo
            .findByCandidateId(candidate.getId())
            .map(CandidateEmbedding::getEmbedding)
            .orElseGet(() -> generateEmbedding(candidate));

        double maxSimilarity = benchmarks.stream()
            .mapToDouble(b -> cosineSimilarity(candidateEmbedding, b.getEmbedding()))
            .max().orElse(0.0);

        double skillsScore = computeSkillsOverlap(candidate, benchmarks);
        double finalScore  = (maxSimilarity * 0.60) + (skillsScore * 0.40);

        return new ShortlistScore(candidate, maxSimilarity, skillsScore, finalScore);
    }

    private double computeSkillsOverlap(Candidate candidate,
                                          List<BenchmarkProfile> benchmarks) {
        Set<String> benchmarkSkills = benchmarks.stream()
            .flatMap(b -> b.getSkills().stream())
            .map(String::toLowerCase).collect(Collectors.toSet());

        Set<String> candidateSkills = Optional.ofNullable(candidate.getSkills())
            .orElse(Collections.emptyList()).stream()
            .map(String::toLowerCase).collect(Collectors.toSet());

        if (benchmarkSkills.isEmpty()) return 0.0;
        long intersection = candidateSkills.stream()
            .filter(benchmarkSkills::contains).count();
        return (double) intersection / benchmarkSkills.size();
    }

    private double cosineSimilarity(float[] a, float[] b) {
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot   += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom == 0 ? 0.0 : dot / denom;
    }

    private float[] generateEmbedding(Candidate candidate) {
        EmbeddingResponse r = embeddingClient.embedForResponse(
            List.of(candidate.getFullName() + " " + String.join(" ", candidate.getSkills())));
        List<Double> out = r.getResults().get(0).getOutput();
        float[] arr = new float[out.size()];
        for (int i = 0; i < out.size(); i++) arr[i] = out.get(i).floatValue();
        return arr;
    }
}
```

---

## DTOs

```java
public record ShortlistScore(
    Candidate candidate, double similarityScore,
    double skillsScore,  double finalScore) {}

public record ShortlistResult(UUID jobId, List<Shortlist> shortlisted) {}
```

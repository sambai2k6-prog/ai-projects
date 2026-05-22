# AGENT_SOURCING.md — Agent 1: Candidate Sourcing

> **Load this file when:** implementing or modifying the sourcing agent.
> **Depends on:** `docs/ENTITIES.md` (Candidate, JobDescription entities)
> Package: `com.talentflow.agent.sourcing`

---

## RESPONSIBILITY

Sources exactly 20 ranked candidates from LinkedIn, GitHub, AngelList, and
Stack Overflow using parallel virtual-thread searches, then scores each
candidate against the job description using Claude structured output.

---

## SPRING AI CHAT CLIENT BEAN

```java
@Configuration
public class SourcingAiConfig {

    @Bean
    public ChatClient sourcingChatClient(ChatClient.Builder builder) {
        return builder
            .defaultSystem("""
                You are a senior technical recruiter with deep knowledge of software
                engineering roles. You extract structured data and score candidates
                accurately. Always return valid JSON exactly matching the requested schema.
                Never include markdown fences or explanatory text outside the JSON.
                """)
            .build();
    }
}
```

---

## MAIN AGENT CLASS

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class SourcingAgent {

    private final ChatClient sourcingChatClient;
    private final LinkedInSearchTool linkedInTool;
    private final GitHubSearchTool gitHubTool;
    private final AngelListSearchTool angelListTool;
    private final StackOverflowSearchTool stackOverflowTool;
    private final CandidateRepository candidateRepository;
    private final EmbeddingClient embeddingClient;
    private final CandidateEmbeddingRepository embeddingRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentAuditService auditService;
    private final JobDescriptionRepository jobDescriptionRepository;

    @AgentAction(value = "SOURCE_CANDIDATES", agent = "SourcingAgent")
    @Transactional
    public SourcingResult sourceCandidates(UUID jobId) {

        JobDescription jd = jobDescriptionRepository.findById(jobId)
            .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

        // 1 — Extract structured keywords from JD
        KeywordExtractionResult keywords = extractKeywords(jd);
        log.info("[SourcingAgent] Extracted {} keywords for job {}", keywords.searchKeywords().size(), jobId);

        // 2 — Parallel search all platforms (Java 21 virtual threads)
        List<RawCandidate> rawCandidates = searchAllPlatforms(keywords);
        log.info("[SourcingAgent] Found {} raw candidates from all platforms", rawCandidates.size());

        // 3 — Score + rank → keep top 20
        List<ScoredCandidate> scored = scoreAndRank(rawCandidates, jd, 20);

        // 4 — Persist candidates + generate embeddings
        List<Candidate> saved = persistCandidates(scored, jd);

        // 5 — Emit Kafka event
        kafkaTemplate.send("talent.candidates.sourced",
            new CandidatesSourcedException(jobId,
                saved.stream().map(Candidate::getId).toList(), saved.size()));

        return new SourcingResult(jobId, saved);
    }

    // --- PRIVATE METHODS ---

    private KeywordExtractionResult extractKeywords(JobDescription jd) {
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
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var f1 = executor.submit(() -> linkedInTool.search(keywords));
            var f2 = executor.submit(() -> gitHubTool.search(keywords));
            var f3 = executor.submit(() -> angelListTool.search(keywords));
            var f4 = executor.submit(() -> stackOverflowTool.search(keywords));

            return Stream.of(f1, f2, f3, f4)
                .flatMap(f -> {
                    try { return f.get(30, TimeUnit.SECONDS).stream(); }
                    catch (Exception e) {
                        log.error("[SourcingAgent] Platform search failed: {}", e.getMessage());
                        return Stream.empty();
                    }
                })
                .collect(Collectors.toList());
        }
    }

    private List<ScoredCandidate> scoreAndRank(List<RawCandidate> raw,
                                                JobDescription jd, int topN) {
        return raw.stream()
            .map(c -> scoreCandidate(c, jd))
            .sorted(Comparator.comparing(ScoredCandidate::matchScore).reversed())
            .limit(topN)
            .toList();
    }

    private ScoredCandidate scoreCandidate(RawCandidate raw, JobDescription jd) {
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
            .entity(ScoredCandidate.class)
            .withRawCandidate(raw);
    }

    @Transactional
    private List<Candidate> persistCandidates(List<ScoredCandidate> scored, JobDescription jd) {
        return scored.stream().map(sc -> {
            Candidate c = new Candidate();
            c.setJobDescription(jd);
            c.setFullName(sc.rawCandidate().fullName());
            c.setEmail(sc.rawCandidate().email());
            c.setLinkedinUrl(sc.rawCandidate().linkedinUrl());
            c.setGithubUrl(sc.rawCandidate().githubUrl());
            c.setCurrentRole(sc.rawCandidate().currentRole());
            c.setYearsExp(sc.rawCandidate().yearsExp());
            c.setSkills(sc.rawCandidate().skills());
            c.setSourcePlatform(sc.rawCandidate().sourcePlatform());
            c.setRawProfile(sc.rawCandidate().rawProfile());
            c.setMatchScore(BigDecimal.valueOf(sc.matchScore()));
            Candidate saved = candidateRepository.save(c);

            // Generate and store embedding
            EmbeddingResponse emb = embeddingClient.embedForResponse(
                List.of(saved.getFullName() + " " + String.join(" ", saved.getSkills())));
            CandidateEmbedding ce = new CandidateEmbedding();
            ce.setCandidate(saved);
            ce.setEmbedding(toFloatArray(emb.getResults().get(0).getOutput()));
            ce.setModelUsed("text-embedding-3-large");
            embeddingRepository.save(ce);

            return saved;
        }).toList();
    }

    private float[] toFloatArray(List<Double> doubles) {
        float[] arr = new float[doubles.size()];
        for (int i = 0; i < doubles.size(); i++) arr[i] = doubles.get(i).floatValue();
        return arr;
    }
}
```

---

## PLATFORM SEARCH TOOLS

Generate full implementations. Each tool must use `@Retryable(maxAttempts=3)` and
`@CircuitBreaker(name="platformSearch")`.

```java
@Component
@Slf4j
@RequiredArgsConstructor
public class GitHubSearchTool {
    // Use GitHub Search API v3: GET https://api.github.com/search/users
    // Query: language:{skill} location:{optional} in:bio {keyword}
    // Auth: Bearer token via Authorization header
    // Map GitHub user + repos response → RawCandidate
    // Rate limit: 30 requests/min authenticated — use exponential backoff

    @Value("${github.api.token}") private String token;

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 2))
    @CircuitBreaker(name = "platformSearch", fallbackMethod = "searchFallback")
    public List<RawCandidate> search(KeywordExtractionResult keywords) {
        // implementation
    }

    public List<RawCandidate> searchFallback(KeywordExtractionResult keywords, Exception ex) {
        log.warn("[GitHubSearchTool] Fallback triggered: {}", ex.getMessage());
        return Collections.emptyList();
    }
}

// Generate the same pattern for:
// LinkedInSearchTool  — LinkedIn API v2 (or scraping proxy)
// AngelListSearchTool — Wellfound API
// StackOverflowSearchTool — Stack Exchange API /users endpoint
```

---

## DTOs (Java records)

```java
public record KeywordExtractionResult(
    @JsonProperty("primarySkills")   List<String> primarySkills,
    @JsonProperty("secondarySkills") List<String> secondarySkills,
    @JsonProperty("experienceYears") int experienceYears,
    @JsonProperty("roleType")        String roleType,
    @JsonProperty("searchKeywords")  List<String> searchKeywords,
    @JsonProperty("mustHave")        List<String> mustHave,
    @JsonProperty("niceToHave")      List<String> niceToHave
) {}

public record ScoredCandidate(
    @JsonProperty("score")         double matchScore,
    @JsonProperty("reasoning")     String reasoning,
    @JsonProperty("matchedSkills") List<String> matchedSkills,
    @JsonProperty("gaps")          List<String> gaps,
    RawCandidate rawCandidate       // not from JSON, set programmatically
) {
    public ScoredCandidate withRawCandidate(RawCandidate rc) {
        return new ScoredCandidate(matchScore, reasoning, matchedSkills, gaps, rc);
    }
}

public record RawCandidate(
    String fullName, String email, String phone,
    String linkedinUrl, String githubUrl, String currentRole,
    Integer yearsExp, List<String> skills, String sourcePlatform,
    Map<String, Object> rawProfile
) {
    public String toJsonString() {
        // serialise to JSON string via ObjectMapper
    }
}

public record SourcingResult(UUID jobId, List<Candidate> candidates) {
    public int count() { return candidates.size(); }
}
```

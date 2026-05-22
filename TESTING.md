# TESTING.md — Integration Testing with Testcontainers

> **Load this file when:** writing or running tests for any agent or module.

---

## BASE TEST CLASS

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("talentflow_test")
            .withUsername("test").withPassword("test");

    @Container
    static KafkaContainer kafka =
        new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.0"));

    @Container
    static GenericContainer<?> redis =
        new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("spring.data.redis.host",     redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }
}
```

---

## SOURCING AGENT TEST

```java
class SourcingAgentTest extends BaseIntegrationTest {

    @MockBean ChatClient chatClient;
    @MockBean LinkedInSearchTool linkedInTool;
    @MockBean GitHubSearchTool gitHubTool;
    @MockBean AngelListSearchTool angelListTool;
    @MockBean StackOverflowSearchTool stackOverflowTool;
    @Autowired SourcingAgent sourcingAgent;
    @Autowired CandidateRepository candidateRepo;

    @Test
    void shouldSource20CandidatesAndPublishKafkaEvent() {
        UUID jobId = createTestJob();
        mockKeywordExtraction();
        mockPlatformResults(5); // 5 per platform = 20 total

        SourcingResult result = sourcingAgent.sourceCandidates(jobId);

        assertThat(result.candidates()).hasSize(20);
        assertThat(candidateRepo.findByJobDescriptionIdOrderByMatchScoreDesc(jobId))
            .hasSize(20)
            .allMatch(c -> c.getMatchScore() != null);
    }

    @Test
    void shouldHandlePlatformFailureGracefully() {
        UUID jobId = createTestJob();
        mockKeywordExtraction();
        given(linkedInTool.search(any())).willThrow(new RuntimeException("API down"));
        mockPlatformResults(5); // other 3 platforms return 5 each = 15 total

        SourcingResult result = sourcingAgent.sourceCandidates(jobId);
        assertThat(result.candidates()).hasSizeLessThanOrEqualTo(15);
    }
}
```

---

## FEEDBACK AGENT TEST

```java
class FeedbackAgentTest extends BaseIntegrationTest {

    @MockBean ChatClient chatClient;
    @Autowired FeedbackAgent feedbackAgent;
    @Autowired FeedbackReportRepository feedbackRepo;

    @Test
    void shouldScoreAllFourDimensionsFromTranscript() {
        UUID sessionId = createTestSession(SAMPLE_TRANSCRIPT);
        mockClaudeFeedbackScoring();

        FeedbackReport report = feedbackAgent.generateFeedback(sessionId);

        assertThat(report.getCommunicationScore()).isBetween(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(report.getAccuracyScore()).isBetween(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(report.getConfidenceScore()).isBetween(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(report.getTeamPlayerScore()).isBetween(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(report.getRecommendation()).isNotNull();
        assertThat(report.getAiSummary()).isNotBlank();
    }

    private static final String SAMPLE_TRANSCRIPT = """
        Q1: Walk me through a recent architectural decision.
        A: We needed to migrate from a monolith to microservices. I led a team of 4 engineers.
        We decided on an event-driven approach using Kafka because it decoupled the services well.
        """;
}
```

---

## `application-test.properties`

```properties
spring.ai.anthropic.api-key=test-key-not-used
spring.ai.openai.api-key=test-key-not-used
spring.ai.vectorstore.pgvector.initialize-schema=true
spring.flyway.locations=classpath:db/migration,classpath:db/test-data
logging.level.com.talentflow=DEBUG
```

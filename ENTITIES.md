# ENTITIES.md — JPA Entity Classes

> **Load this file when:** creating or editing entity classes, repositories,
> or any Spring Data JPA queries.
> Package for all entities: `com.talentflow.core.entity`

---

## BASE ENTITY PATTERN

All entities extend `StandardEntity` (JMIX provides `id`, `version`, audit fields).
Use `@JmixEntity` on every entity class.

```java
// Converters needed — generate both in com.talentflow.core.converter:

@Converter(autoApply = false)
public class StringArrayConverter implements AttributeConverter<List<String>, String> {
    // Serialize List<String> ↔ PostgreSQL text[] using Jackson ObjectMapper
}

@Converter(autoApply = false)
public class JsonbConverter implements AttributeConverter<Map<String, Object>, String> {
    // Serialize Map<String,Object> ↔ PostgreSQL JSONB using Jackson ObjectMapper
}
```

---

## ENTITY: JobDescription

```java
@JmixEntity
@Table(name = "job_description")
@Entity
public class JobDescription {
    @JmixGeneratedValue @Id UUID id;

    @Column(name = "title", nullable = false)          String title;
    @Column(name = "description", nullable = false)
    @Lob                                               String description;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "keywords", columnDefinition = "text[]")
    List<String> keywords;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "required_skills", columnDefinition = "text[]")
    List<String> requiredSkills;

    @Column(name = "experience_min")                   Integer experienceMin;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)                       JobStatus status; // ACTIVE, CLOSED, DRAFT

    // JMIX audit: createdBy, createdDate, updatedDate via @CreatedBy/@CreatedDate
    // JMIX soft delete: deletedBy, deleteTs via @DeletedBy/@DeletedDate
}
```

---

## ENTITY: Candidate

```java
@JmixEntity
@Table(name = "candidate")
@Entity
public class Candidate {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)     JobDescription jobDescription;

    @Column(name = "full_name", nullable = false)      String fullName;
    @Column(name = "email")                            String email;
    @Column(name = "phone")                            String phone;
    @Column(name = "linkedin_url", length = 500)       String linkedinUrl;
    @Column(name = "github_url",   length = 500)       String githubUrl;
    @Column(name = "current_role")                     String currentRole;
    @Column(name = "years_exp")                        Integer yearsExp;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "skills", columnDefinition = "text[]")
    List<String> skills;

    @Column(name = "source_platform")                  String sourcePlatform;

    @Convert(converter = JsonbConverter.class)
    @Column(name = "raw_profile", columnDefinition = "jsonb")
    Map<String, Object> rawProfile;

    @Column(name = "match_score", precision = 5, scale = 2)
    BigDecimal matchScore;

    @Column(name = "sourced_at")
    @CreatedDate                                       Instant sourcedAt;
}
```

---

## ENTITY: CandidateEmbedding

```java
@JmixEntity
@Table(name = "candidate_embedding")
@Entity
public class CandidateEmbedding {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false) Candidate candidate;

    // Store as float[] — Spring AI VectorStore manages pgvector column
    @Column(name = "embedding", columnDefinition = "vector(1536)")
    float[] embedding;

    @Column(name = "model_used")                         String modelUsed;

    @Column(name = "created_at")
    @CreatedDate                                         Instant createdAt;
}
```

---

## ENTITY: BenchmarkProfile

```java
@JmixEntity
@Table(name = "benchmark_profile")
@Entity
public class BenchmarkProfile {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false) JobDescription jobDescription;

    @Column(name = "name", nullable = false)       String name;

    @Column(name = "embedding", columnDefinition = "vector(1536)")
    float[] embedding;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "skills", columnDefinition = "text[]")
    List<String> skills;

    @Column(name = "notes") @Lob               String notes;
}
```

---

## ENTITY: Shortlist

```java
@JmixEntity
@Table(name = "shortlist")
@Entity
public class Shortlist {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)       JobDescription jobDescription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false) Candidate candidate;

    @Column(name = "similarity_score", precision = 5, scale = 4) BigDecimal similarityScore;
    @Column(name = "skills_score",     precision = 5, scale = 2) BigDecimal skillsScore;
    @Column(name = "final_score",      precision = 5, scale = 2) BigDecimal finalScore;
    @Column(name = "rank_position")                              Integer rankPosition;
    @Column(name = "shortlisted_at")   @CreatedDate             Instant shortlistedAt;
}
```

---

## ENTITY: InterviewSchedule

```java
@JmixEntity
@Table(name = "interview_schedule")
@Entity
public class InterviewSchedule {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false) Candidate candidate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)       JobDescription jobDescription;

    @Column(name = "scheduled_at", nullable = false)     Instant scheduledAt;
    @Column(name = "duration_mins")                      Integer durationMins;
    @Column(name = "video_room_url",    length = 500)    String videoRoomUrl;
    @Column(name = "video_room_id")                      String videoRoomId;
    @Column(name = "calendar_event_id")                  String calendarEventId;
    @Column(name = "email_sent")                         Boolean emailSent;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    ScheduleStatus status; // SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED
}
```

---

## ENTITY: InterviewSession

```java
@JmixEntity
@Table(name = "interview_session")
@Entity
public class InterviewSession {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id",  nullable = false) InterviewSchedule schedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false) Candidate candidate;

    @Column(name = "started_at")                         Instant startedAt;
    @Column(name = "ended_at")                           Instant endedAt;
    @Column(name = "recording_url",    length = 500)     String recordingUrl;
    @Column(name = "full_transcript")  @Lob             String fullTranscript;

    @Column(name = "session_status", nullable = false)
    @Enumerated(EnumType.STRING)
    SessionStatus sessionStatus; // PENDING, IN_PROGRESS, COMPLETED, FAILED
}
```

---

## ENTITY: InterviewAnswer

```java
@JmixEntity
@Table(name = "interview_answer")
@Entity
public class InterviewAnswer {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id",  nullable = false)  InterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)  InterviewQuestion question;

    @Column(name = "answer_text")      @Lob              String answerText;
    @Column(name = "answer_audio_url", length = 500)     String answerAudioUrl;
    @Column(name = "recorded_at")                        Instant recordedAt;
}
```

---

## ENTITY: InterviewQuestion

```java
@JmixEntity
@Table(name = "interview_question")
@Entity
public class InterviewQuestion {
    @JmixGeneratedValue @Id UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)  JobDescription jobDescription;

    @Column(name = "question_text", nullable = false) @Lob  String questionText;
    @Column(name = "category")                              String category;
    @Column(name = "order_index", nullable = false)         Integer orderIndex;
    @Column(name = "is_active",   nullable = false)         Boolean isActive;
}
```

---

## ENTITY: FeedbackReport

```java
@JmixEntity
@Table(name = "feedback_report")
@Entity
public class FeedbackReport {
    @JmixGeneratedValue @Id UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id",   nullable = false)  InterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)  Candidate candidate;

    @Column(name = "communication_score",  precision = 5, scale = 2) BigDecimal communicationScore;
    @Column(name = "accuracy_score",       precision = 5, scale = 2) BigDecimal accuracyScore;
    @Column(name = "confidence_score",     precision = 5, scale = 2) BigDecimal confidenceScore;
    @Column(name = "team_player_score",    precision = 5, scale = 2) BigDecimal teamPlayerScore;
    @Column(name = "overall_score",        precision = 5, scale = 2) BigDecimal overallScore;

    @Column(name = "ai_summary")           @Lob     String aiSummary;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "strengths",    columnDefinition = "text[]")
    List<String> strengths;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "improvements", columnDefinition = "text[]")
    List<String> improvements;

    @Column(name = "recommendation")
    @Enumerated(EnumType.STRING)
    Recommendation recommendation; // STRONGLY_RECOMMEND, RECOMMEND, CONDITIONAL, DO_NOT_RECOMMEND

    @Column(name = "recommendation_notes") @Lob  String recommendationNotes;
    @Column(name = "pdf_report_path",  length = 500) String pdfReportPath;
    @Column(name = "generated_at")   @CreatedDate    Instant generatedAt;
}
```

---

## REPOSITORIES — `com.talentflow.core.repository`

Generate all repositories extending `JpaRepository<Entity, UUID>`:

```java
public interface CandidateRepository extends JpaRepository<Candidate, UUID> {
    List<Candidate> findByJobDescriptionIdOrderByMatchScoreDesc(UUID jobId);
    List<Candidate> findByJobDescriptionIdAndMatchScoreGreaterThan(UUID jobId, BigDecimal min);
}

public interface ShortlistRepository extends JpaRepository<Shortlist, UUID> {
    List<Shortlist> findByJobDescriptionIdOrderByRankPosition(UUID jobId);
    List<Shortlist> findTop3ByJobDescriptionIdOrderByFinalScoreDesc(UUID jobId);
}

public interface InterviewScheduleRepository extends JpaRepository<InterviewSchedule, UUID> {
    List<InterviewSchedule> findByStatusAndScheduledAtBefore(ScheduleStatus status, Instant time);
}

public interface FeedbackReportRepository extends JpaRepository<FeedbackReport, UUID> {
    Optional<FeedbackReport> findByCandidateId(UUID candidateId);
    List<FeedbackReport> findBySessionId(UUID sessionId);
}

// Also generate: JobDescriptionRepository, BenchmarkProfileRepository,
// InterviewSessionRepository, InterviewAnswerRepository,
// InterviewQuestionRepository, PipelineRunRepository, AgentAuditLogRepository
```

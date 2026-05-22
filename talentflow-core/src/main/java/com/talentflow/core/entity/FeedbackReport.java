package com.talentflow.core.entity;

import com.talentflow.core.converter.StringArrayConverter;
import com.talentflow.core.entity.enums.Recommendation;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@JmixEntity(name = "tf_FeedbackReport")
@Entity
@Table(name = "feedback_report")
@Getter
@Setter
@NoArgsConstructor
public class FeedbackReport {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "generated_at")
    private Instant generatedAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private InterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id")
    private Candidate candidate;

    @Column(name = "communication_score", precision = 5, scale = 2)
    private BigDecimal communicationScore;

    @Column(name = "accuracy_score", precision = 5, scale = 2)
    private BigDecimal accuracyScore;

    @Column(name = "confidence_score", precision = 5, scale = 2)
    private BigDecimal confidenceScore;

    @Column(name = "team_player_score", precision = 5, scale = 2)
    private BigDecimal teamPlayerScore;

    @Column(name = "overall_score", precision = 5, scale = 2)
    private BigDecimal overallScore;

    @Lob
    @Column(name = "ai_summary")
    private String aiSummary;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "strengths", columnDefinition = "text[]")
    private List<String> strengths = new ArrayList<>();

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "improvements", columnDefinition = "text[]")
    private List<String> improvements = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation", length = 50)
    private Recommendation recommendation;

    @Lob
    @Column(name = "recommendation_notes")
    private String recommendationNotes;

    @Column(name = "pdf_report_path", length = 500)
    private String pdfReportPath;
}

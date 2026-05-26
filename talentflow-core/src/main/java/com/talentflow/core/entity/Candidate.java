package com.talentflow.core.entity;

import com.talentflow.core.converter.JsonbConverter;
import com.talentflow.core.converter.StringArrayConverter;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@JmixEntity(name = "tf_Candidate")
@Entity
@Table(name = "candidate")
@Getter
@Setter
@NoArgsConstructor
public class Candidate {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private JobDescription jobDescription;

    @Column(name = "full_name", nullable = false, length = 512)
    private String fullName;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(name = "github_url", length = 500)
    private String githubUrl;

    @Column(name = "current_position", length = 512)
    private String currentPosition;

    @Column(name = "years_exp")
    private Integer yearsExp;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "skills", columnDefinition = "text[]")
    private List<String> skills = new ArrayList<>();

    @Column(name = "source_platform", length = 255)
    private String sourcePlatform;

    @Column(name = "match_score", precision = 5, scale = 2)
    private BigDecimal matchScore;

    @Convert(converter = JsonbConverter.class)
    @Column(name = "raw_profile", columnDefinition = "jsonb")
    private Map<String, Object> rawProfile = new HashMap<>();

    @CreatedDate
    @Column(name = "sourced_at")
    private Instant sourcedAt;
}

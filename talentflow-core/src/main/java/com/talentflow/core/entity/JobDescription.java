package com.talentflow.core.entity;

import com.talentflow.core.converter.StringArrayConverter;
import com.talentflow.core.entity.enums.JobStatus;
import io.jmix.core.annotation.DeletedBy;
import io.jmix.core.annotation.DeletedDate;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@JmixEntity(name = "tf_JobDescription")
@Entity
@Table(name = "job_description")
@Getter
@Setter
@NoArgsConstructor
public class JobDescription {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "title", nullable = false, length = 512)
    private String title;

    @Lob
    @Column(name = "description", nullable = false)
    private String description;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "keywords", columnDefinition = "text[]")
    private List<String> keywords = new ArrayList<>();

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "required_skills", columnDefinition = "text[]")
    private List<String> requiredSkills = new ArrayList<>();

    @Column(name = "experience_min")
    private Integer experienceMin;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private JobStatus status = JobStatus.DRAFT;

    @CreatedBy
    @Column(name = "created_by", length = 255)
    private String createdBy;

    @CreatedDate
    @Column(name = "created_date")
    private OffsetDateTime createdDate;

    @LastModifiedBy
    @Column(name = "last_modified_by", length = 255)
    private String lastModifiedBy;

    @LastModifiedDate
    @Column(name = "last_modified_date")
    private OffsetDateTime lastModifiedDate;

    @DeletedBy
    @Column(name = "deleted_by", length = 255)
    private String deletedBy;

    @DeletedDate
    @Column(name = "delete_ts")
    private OffsetDateTime deleteTs;
}

package com.talentflow.core.entity;

import com.talentflow.core.converter.JsonbConverter;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@JmixEntity(name = "tf_PipelineRun")
@Entity
@Table(name = "pipeline_run")
@Getter
@Setter
@NoArgsConstructor
public class PipelineRun {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "current_stage", nullable = false, length = 100)
    private String currentStage;

    @Column(name = "stage_status", nullable = false, length = 100)
    private String stageStatus;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Lob
    @Column(name = "error_message")
    private String errorMessage;

    @Convert(converter = JsonbConverter.class)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private Map<String, Object> metadata = new HashMap<>();
}

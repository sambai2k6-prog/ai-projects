package com.talentflow.core.entity;

import com.talentflow.core.converter.StringArrayConverter;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@JmixEntity(name = "tf_BenchmarkProfile")
@Entity
@Table(name = "benchmark_profile")
@Getter
@Setter
@NoArgsConstructor
public class BenchmarkProfile {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private JobDescription jobDescription;

    @Column(name = "name", nullable = false, length = 512)
    private String name;

    @Column(name = "embedding", columnDefinition = "vector(1536)")
    private float[] embedding;

    @Convert(converter = StringArrayConverter.class)
    @Column(name = "skills", columnDefinition = "text[]")
    private List<String> skills = new ArrayList<>();

    @Lob
    @Column(name = "notes")
    private String notes;
}

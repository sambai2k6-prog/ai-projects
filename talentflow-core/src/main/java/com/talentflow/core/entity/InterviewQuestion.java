package com.talentflow.core.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@JmixEntity(name = "tf_InterviewQuestion")
@Entity
@Table(name = "interview_question")
@Getter
@Setter
@NoArgsConstructor
public class InterviewQuestion {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private JobDescription jobDescription;

    @Lob
    @Column(name = "question_text", nullable = false)
    private String questionText;

    @Column(name = "category", length = 255)
    private String category;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex = 0;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;
}

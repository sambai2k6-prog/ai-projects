package com.talentflow.core.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@JmixEntity(name = "tf_InterviewAnswer")
@Entity
@Table(name = "interview_answer")
@Getter
@Setter
@NoArgsConstructor
public class InterviewAnswer {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private InterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id")
    private InterviewQuestion question;

    @Lob
    @Column(name = "answer_text")
    private String answerText;

    @Column(name = "answer_audio_url", length = 500)
    private String answerAudioUrl;

    @Column(name = "recorded_at")
    private Instant recordedAt;
}

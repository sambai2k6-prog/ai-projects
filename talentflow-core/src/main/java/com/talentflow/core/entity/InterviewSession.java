package com.talentflow.core.entity;

import com.talentflow.core.entity.enums.SessionStatus;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;

import java.time.Instant;
import java.util.UUID;

@JmixEntity(name = "tf_InterviewSession")
@Entity
@Table(name = "interview_session")
@Getter
@Setter
@NoArgsConstructor
public class InterviewSession {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at")
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id")
    private InterviewSchedule schedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id")
    private Candidate candidate;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "recording_url", length = 500)
    private String recordingUrl;

    @Lob
    @Column(name = "full_transcript")
    private String fullTranscript;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_status", nullable = false, length = 50)
    private SessionStatus sessionStatus;
}

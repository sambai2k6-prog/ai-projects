package com.talentflow.core.entity;

import com.talentflow.core.entity.enums.ScheduleStatus;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;

import java.time.Instant;
import java.util.UUID;

@JmixEntity(name = "tf_InterviewSchedule")
@Entity
@Table(name = "interview_schedule")
@Getter
@Setter
@NoArgsConstructor
public class InterviewSchedule {

    @Id
    @JmixGeneratedValue
    @Column(name = "id", nullable = false)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at")
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id")
    private Candidate candidate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private JobDescription jobDescription;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "duration_mins")
    private Integer durationMins = 45;

    @Column(name = "video_room_url", length = 500)
    private String videoRoomUrl;

    @Column(name = "video_room_id", length = 255)
    private String videoRoomId;

    @Column(name = "calendar_event_id", length = 255)
    private String calendarEventId;

    @Column(name = "email_sent")
    private Boolean emailSent = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ScheduleStatus status;
}

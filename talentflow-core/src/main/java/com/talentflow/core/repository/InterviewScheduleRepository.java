package com.talentflow.core.repository;

import com.talentflow.core.entity.InterviewSchedule;
import com.talentflow.core.entity.enums.ScheduleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface InterviewScheduleRepository extends JpaRepository<InterviewSchedule, UUID> {

    List<InterviewSchedule> findByStatusAndScheduledAtBefore(ScheduleStatus status, Instant time);

    List<InterviewSchedule> findByJobDescriptionId(UUID jobId);
}

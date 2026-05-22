package com.talentflow.core.repository;

import com.talentflow.core.entity.InterviewSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InterviewSessionRepository extends JpaRepository<InterviewSession, UUID> {

    Optional<InterviewSession> findByScheduleId(UUID scheduleId);

    List<InterviewSession> findByCandidateId(UUID candidateId);
}

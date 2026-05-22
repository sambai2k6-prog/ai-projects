package com.talentflow.core.repository;

import com.talentflow.core.entity.FeedbackReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FeedbackReportRepository extends JpaRepository<FeedbackReport, UUID> {

    Optional<FeedbackReport> findByCandidateId(UUID candidateId);

    Optional<FeedbackReport> findBySessionId(UUID sessionId);

    long countBySession_Schedule_JobDescription_Id(UUID jobId);
}

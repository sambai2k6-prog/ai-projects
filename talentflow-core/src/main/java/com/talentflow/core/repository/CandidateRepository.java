package com.talentflow.core.repository;

import com.talentflow.core.entity.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Repository
public interface CandidateRepository extends JpaRepository<Candidate, UUID> {

    List<Candidate> findByJobDescriptionIdOrderByMatchScoreDesc(UUID jobId);

    List<Candidate> findByJobDescriptionIdAndMatchScoreGreaterThan(UUID jobId, BigDecimal min);

    long countByJobDescriptionId(UUID jobId);
}

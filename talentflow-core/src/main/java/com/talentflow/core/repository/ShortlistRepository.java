package com.talentflow.core.repository;

import com.talentflow.core.entity.Shortlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ShortlistRepository extends JpaRepository<Shortlist, UUID> {

    List<Shortlist> findByJobDescriptionIdOrderByRankPosition(UUID jobId);

    List<Shortlist> findTop3ByJobDescriptionIdOrderByFinalScoreDesc(UUID jobId);

    boolean existsByJobDescriptionIdAndCandidateId(UUID jobId, UUID candidateId);
}

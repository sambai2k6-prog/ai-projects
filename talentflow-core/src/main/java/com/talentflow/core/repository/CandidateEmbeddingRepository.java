package com.talentflow.core.repository;

import com.talentflow.core.entity.CandidateEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CandidateEmbeddingRepository extends JpaRepository<CandidateEmbedding, UUID> {

    Optional<CandidateEmbedding> findByCandidateId(UUID candidateId);
}

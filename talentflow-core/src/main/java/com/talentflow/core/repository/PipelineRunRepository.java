package com.talentflow.core.repository;

import com.talentflow.core.entity.PipelineRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PipelineRunRepository extends JpaRepository<PipelineRun, UUID> {

    Optional<PipelineRun> findTopByJobIdOrderByStartedAtDesc(UUID jobId);

    List<PipelineRun> findByJobId(UUID jobId);
}

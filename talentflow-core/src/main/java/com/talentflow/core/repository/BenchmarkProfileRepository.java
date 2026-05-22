package com.talentflow.core.repository;

import com.talentflow.core.entity.BenchmarkProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BenchmarkProfileRepository extends JpaRepository<BenchmarkProfile, UUID> {

    List<BenchmarkProfile> findByJobDescriptionId(UUID jobId);
}

package com.talentflow.core.repository;

import com.talentflow.core.entity.JobDescription;
import com.talentflow.core.entity.enums.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface JobDescriptionRepository extends JpaRepository<JobDescription, UUID> {

    List<JobDescription> findByStatus(JobStatus status);

    Optional<JobDescription> findByIdAndStatus(UUID id, JobStatus status);
}

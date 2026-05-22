package com.talentflow.core.repository;

import com.talentflow.core.entity.InterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InterviewQuestionRepository extends JpaRepository<InterviewQuestion, UUID> {

    List<InterviewQuestion> findByJobDescriptionIdAndIsActiveTrueOrderByOrderIndex(UUID jobId);

    List<InterviewQuestion> findByJobDescriptionId(UUID jobId);
}

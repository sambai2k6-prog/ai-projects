package com.talentflow.core.repository;

import com.talentflow.core.entity.InterviewAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InterviewAnswerRepository extends JpaRepository<InterviewAnswer, UUID> {

    List<InterviewAnswer> findBySessionId(UUID sessionId);

    List<InterviewAnswer> findBySessionIdOrderByRecordedAt(UUID sessionId);
}

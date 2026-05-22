package com.talentflow.app.controller;

import com.talentflow.core.entity.Candidate;
import com.talentflow.core.entity.FeedbackReport;
import com.talentflow.core.repository.CandidateRepository;
import com.talentflow.core.repository.FeedbackReportRepository;
import com.talentflow.core.repository.ShortlistRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/candidates")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Candidates", description = "Candidate management and retrieval endpoints")
public class CandidateController {

    private final CandidateRepository candidateRepository;
    private final ShortlistRepository shortlistRepository;
    private final FeedbackReportRepository feedbackReportRepository;

    @GetMapping("/{jobId}")
    @Operation(
            summary = "List all candidates for a job",
            description = "Returns all sourced candidates for the given job description, ordered by match score descending."
    )
    public ResponseEntity<List<Candidate>> getCandidatesByJob(
            @Parameter(description = "UUID of the job description") @PathVariable UUID jobId) {
        List<Candidate> candidates = candidateRepository.findByJobDescriptionIdOrderByMatchScoreDesc(jobId);
        return ResponseEntity.ok(candidates);
    }

    @GetMapping("/shortlisted/{jobId}")
    @Operation(
            summary = "List shortlisted candidates for a job",
            description = "Returns candidates with a match score above the shortlisting threshold (70.0)."
    )
    public ResponseEntity<List<Candidate>> getShortlistedCandidates(
            @Parameter(description = "UUID of the job description") @PathVariable UUID jobId) {
        // Return candidates with match score >= 70 (shortlisting threshold)
        List<Candidate> shortlisted = candidateRepository
                .findByJobDescriptionIdAndMatchScoreGreaterThan(jobId, new BigDecimal("70.0"));
        return ResponseEntity.ok(shortlisted);
    }

    @GetMapping("/feedback/{candidateId}")
    @Operation(
            summary = "Get feedback report for a candidate",
            description = "Returns the AI-generated feedback report for the given candidate after their interview."
    )
    public ResponseEntity<FeedbackReport> getCandidateFeedback(
            @Parameter(description = "UUID of the candidate") @PathVariable UUID candidateId) {
        return feedbackReportRepository.findByCandidateId(candidateId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}

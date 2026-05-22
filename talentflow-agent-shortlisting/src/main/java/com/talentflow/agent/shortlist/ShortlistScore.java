package com.talentflow.agent.shortlist;

import com.talentflow.core.entity.Candidate;

public record ShortlistScore(
        Candidate candidate,
        double similarityScore,
        double skillsScore,
        double finalScore
) {}

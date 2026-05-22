package com.talentflow.agent.shortlist;

import com.talentflow.core.entity.Shortlist;

import java.util.List;
import java.util.UUID;

public record ShortlistResult(UUID jobId, List<Shortlist> shortlisted) {}

package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.logging.RunLog;
import com.example.gen_ai_assignment.mcp.ActionResult;

import java.util.List;

public record PipelineResult(
        String runId,
        List<PlanSection> outline,
        List<ExpandedSection> finalSections,
        String transcript,
        CriticReport finalCriticReport,
        int revisionRounds,
        ActionResult actionResult,
        RunLog runLog) {
}

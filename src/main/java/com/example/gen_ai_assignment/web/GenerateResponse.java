package com.example.gen_ai_assignment.web;

import com.example.gen_ai_assignment.agent.CriticReport;
import com.example.gen_ai_assignment.agent.ExpandedSection;
import com.example.gen_ai_assignment.agent.PlanSection;

import java.util.List;
import java.util.Map;

public record GenerateResponse(
        String runId,
        List<PlanSection> outline,
        List<ExpandedSection> sections,
        String transcript,
        CriticReport finalCriticReport,
        int revisionRounds,
        boolean saved,
        boolean confirmationRequired,
        String saveMessage,
        String transcriptPath,
        String audioPath,
        Map<String, Long> stageMs,
        long totalMs,
        int promptTokens,
        int completionTokens,
        int embeddingTokens,
        List<String> agentTrace) {
}

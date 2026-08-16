package com.example.gen_ai_assignment.logging;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-stage latency and token accounting for one pipeline run (Session 1 cost
 * awareness + Session 7 latency logging). Plain mutable accumulator; Jackson
 * serializes it via getters when written to output/<runId>/run-log.json.
 */
public class RunLog {

    private final String runId;
    private final Map<String, Long> stageMs = new LinkedHashMap<>();
    private final List<String> agentTrace = new ArrayList<>();
    private int promptTokens;
    private int completionTokens;
    private int embeddingTokens;
    private long totalMs;

    public RunLog(String runId) {
        this.runId = runId;
    }

    public void addStageMs(String stage, long ms) {
        stageMs.merge(stage, ms, Long::sum);
    }

    public void addChatTokens(int prompt, int completion) {
        this.promptTokens += prompt;
        this.completionTokens += completion;
    }

    public void addEmbeddingTokens(int tokens) {
        this.embeddingTokens += tokens;
    }

    public void addAgentTrace(String line) {
        agentTrace.add(line);
    }

    public void setTotalMs(long totalMs) {
        this.totalMs = totalMs;
    }

    public String getRunId() {
        return runId;
    }

    public Map<String, Long> getStageMs() {
        return stageMs;
    }

    public List<String> getAgentTrace() {
        return agentTrace;
    }

    public int getPromptTokens() {
        return promptTokens;
    }

    public int getCompletionTokens() {
        return completionTokens;
    }

    public int getEmbeddingTokens() {
        return embeddingTokens;
    }

    public long getTotalMs() {
        return totalMs;
    }
}

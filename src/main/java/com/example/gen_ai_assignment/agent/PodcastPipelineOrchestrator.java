package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.config.PipelineProperties;
import com.example.gen_ai_assignment.logging.RunLog;
import com.example.gen_ai_assignment.logging.StageTimer;
import com.example.gen_ai_assignment.logging.TimedResult;
import com.example.gen_ai_assignment.mcp.ActionAgent;
import com.example.gen_ai_assignment.mcp.ActionResult;
import com.example.gen_ai_assignment.openai.ChatResult;
import com.example.gen_ai_assignment.openai.EmbeddingResult;
import com.example.gen_ai_assignment.openai.OpenAiClient;
import com.example.gen_ai_assignment.openai.TtsResult;
import com.example.gen_ai_assignment.rag.Chunk;
import com.example.gen_ai_assignment.rag.DocumentChunker;
import com.example.gen_ai_assignment.rag.Embedder;
import com.example.gen_ai_assignment.rag.InMemoryVectorStore;
import com.example.gen_ai_assignment.rag.ScoredChunk;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wires the plan-and-execute + reflection/critic pipeline end to end
 * (Session 5 architecture: a deliberately chosen named pattern, chosen
 * because long-form narration benefits from an outline step and a
 * self-correction pass that a single one-shot generation can't provide).
 */
@Component
public class PodcastPipelineOrchestrator {

    private final DocumentChunker chunker;
    private final Embedder embedder;
    private final PlannerAgent plannerAgent;
    private final SectionExpanderAgent expanderAgent;
    private final CriticAgent criticAgent;
    private final ActionAgent actionAgent;
    private final OpenAiClient openAiClient;
    private final PipelineProperties pipelineProperties;

    public PodcastPipelineOrchestrator(DocumentChunker chunker, Embedder embedder, PlannerAgent plannerAgent,
                                        SectionExpanderAgent expanderAgent, CriticAgent criticAgent,
                                        ActionAgent actionAgent, OpenAiClient openAiClient,
                                        PipelineProperties pipelineProperties) {
        this.chunker = chunker;
        this.embedder = embedder;
        this.plannerAgent = plannerAgent;
        this.expanderAgent = expanderAgent;
        this.criticAgent = criticAgent;
        this.actionAgent = actionAgent;
        this.openAiClient = openAiClient;
        this.pipelineProperties = pipelineProperties;
    }

    public PipelineResult generate(String documentPath, String topic, boolean confirmOverwrite) {
        long pipelineStart = System.currentTimeMillis();
        String runId = "run-" + UUID.randomUUID().toString().substring(0, 8);
        RunLog runLog = new RunLog(runId);

        String document = readDocument(documentPath);

        TimedResult<List<Chunk>> chunkResult = StageTimer.time(
                () -> chunker.chunk(document, pipelineProperties.chunkSize(), pipelineProperties.chunkOverlap()));
        runLog.addStageMs("chunk_ms", chunkResult.ms());
        List<Chunk> chunks = chunkResult.value();

        TimedResult<EmbeddingResult> embedResult = StageTimer.time(() -> embedder.embedChunks(chunks));
        runLog.addStageMs("embed_ms", embedResult.ms());
        runLog.addEmbeddingTokens(embedResult.value().totalTokens());

        InMemoryVectorStore vectorStore = new InMemoryVectorStore();
        for (int i = 0; i < chunks.size(); i++) {
            vectorStore.add(chunks.get(i), embedResult.value().vectors().get(i));
        }

        String preview = document.substring(0, Math.min(document.length(), 2000));
        TimedResult<PlanOutcome> planResult = StageTimer.time(() -> plannerAgent.plan(topic, preview));
        runLog.addStageMs("plan_llm_ms", planResult.ms());
        runLog.addChatTokens(planResult.value().chatResult().promptTokens(), planResult.value().chatResult().completionTokens());
        List<PlanSection> outline = planResult.value().sections();

        List<ExpandedSection> sections = new ArrayList<>();
        Map<String, List<ScoredChunk>> retrievedBySection = new LinkedHashMap<>();
        long expandMsTotal = 0;

        for (PlanSection section : outline) {
            TimedResult<EmbeddingResult> queryEmbedding = StageTimer.time(
                    () -> embedder.embedQuery(section.title() + ": " + section.goal()));
            runLog.addStageMs("embed_ms", queryEmbedding.ms());
            runLog.addEmbeddingTokens(queryEmbedding.value().totalTokens());

            List<ScoredChunk> retrieved = vectorStore.topK(queryEmbedding.value().vectors().get(0), pipelineProperties.topK());
            retrievedBySection.put(section.title(), retrieved);

            TimedResult<ExpandOutcome> expandResult = StageTimer.time(() -> expanderAgent.expand(section, retrieved));
            expandMsTotal += expandResult.ms();
            runLog.addChatTokens(expandResult.value().chatResult().promptTokens(), expandResult.value().chatResult().completionTokens());
            sections.add(expandResult.value().section());
        }
        runLog.addStageMs("expand_llm_ms", expandMsTotal);

        CriticReport criticReport = null;
        int revisionRounds = 0;
        for (int round = 0; round < pipelineProperties.maxRevisionRounds(); round++) {
            String sourceContext = buildSourceContext(retrievedBySection);
            List<ExpandedSection> currentSections = sections;
            TimedResult<CriticOutcome> criticResult = StageTimer.time(() -> criticAgent.critique(currentSections, sourceContext));
            runLog.addStageMs("critic_llm_ms", criticResult.ms());
            runLog.addChatTokens(criticResult.value().chatResult().promptTokens(), criticResult.value().chatResult().completionTokens());
            criticReport = criticResult.value().report();

            if (!criticReport.anyNeedsRevision()) {
                break;
            }

            revisionRounds++;
            List<ExpandedSection> revised = new ArrayList<>();
            for (ExpandedSection existing : sections) {
                SectionFlag flag = criticReport.flags().stream()
                        .filter(f -> f.title().equals(existing.title()) && f.needsRevision())
                        .findFirst().orElse(null);
                if (flag == null) {
                    revised.add(existing);
                    continue;
                }
                PlanSection originalSection = outline.stream().filter(s -> s.title().equals(existing.title()))
                        .findFirst().orElseThrow();
                List<ScoredChunk> retrieved = retrievedBySection.get(existing.title());
                TimedResult<ExpandOutcome> revisionResult = StageTimer.time(() -> expanderAgent.expand(
                        originalSection.title(), originalSection.goal(), retrieved, flag.unsupportedClaim()));
                runLog.addStageMs("expand_llm_ms", revisionResult.ms());
                runLog.addChatTokens(revisionResult.value().chatResult().promptTokens(), revisionResult.value().chatResult().completionTokens());
                revised.add(revisionResult.value().section());
            }
            sections = revised;
        }

        StringBuilder transcriptBuilder = new StringBuilder();
        for (ExpandedSection section : sections) {
            transcriptBuilder.append(section.title()).append(". ").append(section.narration()).append("\n\n");
        }
        String transcript = transcriptBuilder.toString().trim();

        TimedResult<TtsResult> ttsResult = StageTimer.time(() -> openAiClient.textToSpeech(transcript));
        runLog.addStageMs("tts_ms", ttsResult.ms());

        String outputDir = Path.of(pipelineProperties.outputDir(), runId).toString();
        TimedResult<ActionResult> mcpResult = StageTimer.time(() -> actionAgent.saveOutput(
                transcript, ttsResult.value().audioBytes(), outputDir, confirmOverwrite,
                pipelineProperties.maxToolIterations(), runLog));
        runLog.addStageMs("mcp_ms", mcpResult.ms());

        long totalMs = System.currentTimeMillis() - pipelineStart;
        runLog.setTotalMs(totalMs);

        return new PipelineResult(runId, outline, sections, transcript, criticReport, revisionRounds,
                mcpResult.value(), runLog);
    }

    private String buildSourceContext(Map<String, List<ScoredChunk>> retrievedBySection) {
        Set<String> seen = new LinkedHashSet<>();
        StringBuilder sb = new StringBuilder();
        for (List<ScoredChunk> chunks : retrievedBySection.values()) {
            for (ScoredChunk sc : chunks) {
                if (seen.add(sc.chunk().id())) {
                    sb.append("[").append(sc.chunk().id()).append("] ").append(sc.chunk().text()).append("\n\n");
                }
            }
        }
        return sb.toString();
    }

    private String readDocument(String documentPath) {
        try {
            return Files.readString(Path.of(documentPath));
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read document at " + documentPath + ": " + e.getMessage(), e);
        }
    }
}

package com.example.gen_ai_assignment.web;

import com.example.gen_ai_assignment.agent.PipelineResult;
import com.example.gen_ai_assignment.agent.PodcastPipelineOrchestrator;
import com.example.gen_ai_assignment.config.PipelineProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
public class PodcastController {

    private final PodcastPipelineOrchestrator orchestrator;
    private final PipelineProperties pipelineProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PodcastController(PodcastPipelineOrchestrator orchestrator, PipelineProperties pipelineProperties) {
        this.orchestrator = orchestrator;
        this.pipelineProperties = pipelineProperties;
    }

    @PostMapping("/api/podcast/generate")
    public ResponseEntity<GenerateResponse> generate(@RequestBody GenerateRequest request) {
        if (request.documentPath() == null || request.documentPath().isBlank()) {
            throw new IllegalArgumentException("documentPath is required");
        }

        PipelineResult result = orchestrator.generate(
                request.documentPath(), request.topicOrDefault(), request.confirmOverwriteOrDefault());

        GenerateResponse response = new GenerateResponse(
                result.runId(),
                result.outline(),
                result.finalSections(),
                result.transcript(),
                result.finalCriticReport(),
                result.revisionRounds(),
                result.actionResult().success(),
                result.actionResult().confirmationRequired(),
                result.actionResult().message(),
                result.actionResult().transcriptPath(),
                result.actionResult().audioPath(),
                result.runLog().getStageMs(),
                result.runLog().getTotalMs(),
                result.runLog().getPromptTokens(),
                result.runLog().getCompletionTokens(),
                result.runLog().getEmbeddingTokens(),
                result.runLog().getAgentTrace());

        writeRunLog(result);

        return ResponseEntity.ok(response);
    }

    private void writeRunLog(PipelineResult result) {
        try {
            Path dir = Path.of(pipelineProperties.outputDir(), result.runId());
            Files.createDirectories(dir);
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(dir.resolve("run-log.json").toFile(), result.runLog());
        } catch (IOException e) {
            // Logging the run metrics is best-effort; the podcast itself already saved via MCP.
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadInput(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handlePipelineFailure(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
    }
}

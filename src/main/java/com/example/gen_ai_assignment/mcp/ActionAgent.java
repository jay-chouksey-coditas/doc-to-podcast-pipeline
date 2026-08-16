package com.example.gen_ai_assignment.mcp;

import com.example.gen_ai_assignment.logging.RunLog;
import com.example.gen_ai_assignment.openai.OpenAiRestClient;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Session 4: the one real "action" in this pipeline goes through an explicit
 * Thought / Action / Observation tool-calling loop with a tool_call_id on
 * every call, every call logged, and a MAX_ITERATIONS guard (Session 1
 * "safety on actions" requirement).
 */
@Component
public class ActionAgent {

    private final PodcastMcpClient mcpClient;

    public ActionAgent(PodcastMcpClient mcpClient) {
        this.mcpClient = mcpClient;
    }

    public ActionResult saveOutput(String transcript, byte[] audioBytes, String outputDir,
                                    boolean confirmOverwrite, int maxIterations, RunLog runLog) {
        Path dir = Path.of(outputDir);
        String transcriptPath = dir.resolve("transcript.txt").toAbsolutePath().toString();
        String audioPath = dir.resolve("audio.mp3").toAbsolutePath().toString();

        for (int iteration = 1; iteration <= maxIterations; iteration++) {
            String toolCallId = "call_" + UUID.randomUUID();

            runLog.addAgentTrace("Thought (iteration " + iteration + "): the script and audio are ready; "
                    + "save them to disk via the save_podcast_output MCP tool.");
            runLog.addAgentTrace("Action (iteration " + iteration + ", tool_call_id=" + toolCallId
                    + "): save_podcast_output(outputDir=" + outputDir + ", confirmOverwrite=" + confirmOverwrite + ")");

            Map<String, Object> arguments = new LinkedHashMap<>();
            arguments.put("transcript", transcript);
            arguments.put("audioBase64", OpenAiRestClient.base64(audioBytes));
            arguments.put("outputDir", outputDir);
            arguments.put("confirmOverwrite", confirmOverwrite);

            try {
                JsonNode result = mcpClient.callTool("save_podcast_output", arguments);
                boolean isError = result.path("isError").asBoolean(false);
                String text = result.path("content").path(0).path("text").asText("");

                runLog.addAgentTrace("Observation (iteration " + iteration + ", tool_call_id=" + toolCallId
                        + "): " + text);

                if (!isError) {
                    return new ActionResult(true, false, text, transcriptPath, audioPath);
                }
                if (text.contains("confirmOverwrite")) {
                    // Human-in-the-loop guard tripped: retrying without user input can't help, stop now.
                    return new ActionResult(false, true, text, transcriptPath, audioPath);
                }
            } catch (Exception e) {
                runLog.addAgentTrace("Observation (iteration " + iteration + ", tool_call_id=" + toolCallId
                        + "): ERROR - " + e.getMessage());
            }
        }

        return new ActionResult(false, false,
                "Exceeded MAX_ITERATIONS (" + maxIterations + ") without a successful save.",
                transcriptPath, audioPath);
    }
}

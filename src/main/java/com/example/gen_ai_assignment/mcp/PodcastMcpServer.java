package com.example.gen_ai_assignment.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standalone MCP server (Session 6): a separate Java process speaking JSON-RPC
 * 2.0 over stdio. Exposes exactly one tool, save_podcast_output, which writes
 * the final transcript and narrated audio to disk side by side. Runs as its
 * own process so the tool call is a genuine MCP round-trip, not a hard-coded
 * in-process function call.
 *
 * IMPORTANT: stdout is the transport channel. Nothing but JSON-RPC response
 * lines may be written there; anything else must go to stderr.
 */
public final class PodcastMcpServer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);

        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("jsonrpc", "2.0");
            try {
                JsonNode request = MAPPER.readTree(line);
                response.put("id", request.has("id") ? MAPPER.convertValue(request.get("id"), Object.class) : null);
                Object result = handle(request.path("method").asText(""), request.path("params"));
                response.put("result", result);
            } catch (Exception e) {
                response.put("id", null);
                response.put("error", Map.of("code", -32000, "message", String.valueOf(e.getMessage())));
            }
            out.println(MAPPER.writeValueAsString(response));
            out.flush();
        }
    }

    private static Object handle(String method, JsonNode params) throws IOException {
        return switch (method) {
            case "initialize" -> Map.of(
                    "protocolVersion", "2026-06-18",
                    "capabilities", Map.of("tools", Map.of()),
                    "serverInfo", Map.of("name", "podcast-mcp-server", "version", "1.0.0"));
            case "tools/list" -> Map.of("tools", List.of(toolDefinition()));
            case "tools/call" -> callTool(params);
            default -> throw new IllegalArgumentException("Unknown method: " + method);
        };
    }

    private static Map<String, Object> toolDefinition() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("transcript", Map.of("type", "string", "description", "Final narrated script text"));
        properties.put("audioBase64", Map.of("type", "string", "description", "Base64-encoded MP3 audio bytes"));
        properties.put("outputDir", Map.of("type", "string", "description", "Directory to write transcript.txt and audio.mp3 into"));
        properties.put("confirmOverwrite", Map.of("type", "boolean", "description", "Must be true to overwrite an existing run's files"));

        Map<String, Object> inputSchema = new LinkedHashMap<>();
        inputSchema.put("type", "object");
        inputSchema.put("properties", properties);
        inputSchema.put("required", List.of("transcript", "audioBase64", "outputDir"));

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("name", "save_podcast_output");
        tool.put("description", "Saves the final podcast transcript and narrated audio file side by side on local disk.");
        tool.put("inputSchema", inputSchema);
        return tool;
    }

    private static Map<String, Object> callTool(JsonNode params) throws IOException {
        String name = params.path("name").asText("");
        if (!"save_podcast_output".equals(name)) {
            return errorContent("Unknown tool: " + name);
        }

        JsonNode arguments = params.path("arguments");
        String transcript = arguments.path("transcript").asText("");
        String audioBase64 = arguments.path("audioBase64").asText("");
        String outputDir = arguments.path("outputDir").asText("");
        boolean confirmOverwrite = arguments.path("confirmOverwrite").asBoolean(false);

        if (outputDir.isBlank()) {
            return errorContent("outputDir is required");
        }

        Path dir = Path.of(outputDir);
        Files.createDirectories(dir);
        Path transcriptPath = dir.resolve("transcript.txt");
        Path audioPath = dir.resolve("audio.mp3");

        boolean alreadyExists = Files.exists(transcriptPath) || Files.exists(audioPath);
        if (alreadyExists && !confirmOverwrite) {
            return errorContent("Output already exists at " + dir.toAbsolutePath()
                    + ". Re-call with confirmOverwrite=true to overwrite (human-in-the-loop guard).");
        }

        Files.writeString(transcriptPath, transcript, StandardCharsets.UTF_8);
        Files.write(audioPath, Base64.getDecoder().decode(audioBase64));

        Map<String, Object> textBlock = Map.of("type", "text", "text",
                "Saved transcript to " + transcriptPath.toAbsolutePath()
                        + " and audio to " + audioPath.toAbsolutePath());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", List.of(textBlock));
        result.put("isError", false);
        return result;
    }

    private static Map<String, Object> errorContent(String message) {
        Map<String, Object> textBlock = Map.of("type", "text", "text", message);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", List.of(textBlock));
        result.put("isError", true);
        return result;
    }
}

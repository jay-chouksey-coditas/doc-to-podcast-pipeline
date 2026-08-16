package com.example.gen_ai_assignment.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MCP client (Session 6): launches {@link PodcastMcpServer} as a separate
 * process and speaks JSON-RPC 2.0 to it over its stdio, one line per message.
 * Lazily started, reused across requests, torn down on shutdown.
 */
@Component
public class PodcastMcpClient {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger idCounter = new AtomicInteger(1);

    private Process process;
    private BufferedReader processOut;
    private OutputStream processIn;

    private synchronized void ensureStarted() throws IOException {
        if (process != null && process.isAlive()) {
            return;
        }
        String javaBin = System.getProperty("java.home") + "/bin/java";
        String classpath = System.getProperty("java.class.path");
        ProcessBuilder builder = new ProcessBuilder(
                javaBin, "-cp", classpath, PodcastMcpServer.class.getName());
        builder.redirectErrorStream(false);
        process = builder.start();
        processOut = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        processIn = process.getOutputStream();

        call("initialize", Map.of());
    }

    public synchronized JsonNode callTool(String toolName, Map<String, Object> arguments) throws IOException {
        ensureStarted();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments);
        JsonNode response = call("tools/call", params);
        return response.path("result");
    }

    private JsonNode call(String method, Object params) throws IOException {
        int id = idCounter.getAndIncrement();
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("jsonrpc", "2.0");
        request.put("id", id);
        request.put("method", method);
        request.put("params", params);

        String requestLine = objectMapper.writeValueAsString(request);
        processIn.write((requestLine + "\n").getBytes(StandardCharsets.UTF_8));
        processIn.flush();

        String responseLine = processOut.readLine();
        if (responseLine == null) {
            throw new IOException("MCP server closed its output stream unexpectedly");
        }
        JsonNode response = objectMapper.readTree(responseLine);
        if (response.has("error")) {
            throw new IOException("MCP error: " + response.path("error").path("message").asText());
        }
        return response;
    }

    @PreDestroy
    public synchronized void shutdown() {
        if (process != null) {
            process.destroy();
        }
    }
}

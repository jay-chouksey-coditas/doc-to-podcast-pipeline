package com.example.gen_ai_assignment.openai;

import com.example.gen_ai_assignment.config.OpenAiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiRestClient implements OpenAiClient {

    private final RestClient restClient;
    private final OpenAiProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpenAiRestClient(RestClient.Builder restClientBuilder, OpenAiProperties properties) {
        this.properties = properties;
        this.restClient = restClientBuilder.baseUrl(properties.baseUrl()).build();
    }

    private void requireApiKey() {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY is not set. Export it as an environment variable before calling the API "
                            + "(see README) — this is a placeholder until you add your key.");
        }
    }

    @Override
    public ChatResult chat(List<ChatMessage> messages, double temperature, boolean jsonMode) {
        requireApiKey();
        long start = System.currentTimeMillis();

        List<Map<String, String>> messagePayload = new ArrayList<>();
        for (ChatMessage m : messages) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("role", m.role());
            entry.put("content", m.content());
            messagePayload.add(entry);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.chatModel());
        body.put("messages", messagePayload);
        body.put("temperature", temperature);
        if (jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }

        JsonNode response = restClient.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        long latency = System.currentTimeMillis() - start;

        String content = response.path("choices").path(0).path("message").path("content").asText("");
        int promptTokens = response.path("usage").path("prompt_tokens").asInt(0);
        int completionTokens = response.path("usage").path("completion_tokens").asInt(0);

        return new ChatResult(content, promptTokens, completionTokens, latency);
    }

    @Override
    public EmbeddingResult embed(List<String> texts) {
        requireApiKey();
        long start = System.currentTimeMillis();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.embeddingModel());
        body.put("input", texts);

        JsonNode response = restClient.post()
                .uri("/embeddings")
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        long latency = System.currentTimeMillis() - start;

        List<double[]> vectors = new ArrayList<>();
        for (JsonNode item : response.path("data")) {
            JsonNode embeddingNode = item.path("embedding");
            double[] vector = new double[embeddingNode.size()];
            for (int i = 0; i < embeddingNode.size(); i++) {
                vector[i] = embeddingNode.get(i).asDouble();
            }
            vectors.add(vector);
        }
        int totalTokens = response.path("usage").path("total_tokens").asInt(0);

        return new EmbeddingResult(vectors, totalTokens, latency);
    }

    @Override
    public TtsResult textToSpeech(String text) {
        requireApiKey();
        long start = System.currentTimeMillis();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.ttsModel());
        body.put("voice", properties.ttsVoice());
        body.put("input", text);
        body.put("response_format", "mp3");

        byte[] audioBytes = restClient.post()
                .uri("/audio/speech")
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(byte[].class);

        long latency = System.currentTimeMillis() - start;
        return new TtsResult(audioBytes != null ? audioBytes : new byte[0], latency);
    }

    /** Small helper kept here since only this class talks to the API directly. */
    public static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}

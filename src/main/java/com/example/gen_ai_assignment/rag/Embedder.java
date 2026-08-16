package com.example.gen_ai_assignment.rag;

import com.example.gen_ai_assignment.openai.EmbeddingResult;
import com.example.gen_ai_assignment.openai.OpenAiClient;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class Embedder {

    private final OpenAiClient openAiClient;

    public Embedder(OpenAiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    public EmbeddingResult embedChunks(List<Chunk> chunks) {
        List<String> texts = chunks.stream().map(Chunk::text).toList();
        return openAiClient.embed(texts);
    }

    public EmbeddingResult embedQuery(String query) {
        return openAiClient.embed(List.of(query));
    }
}

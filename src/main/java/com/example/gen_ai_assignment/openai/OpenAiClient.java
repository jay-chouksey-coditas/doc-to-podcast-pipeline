package com.example.gen_ai_assignment.openai;

import java.util.List;

/** Thin seam over the OpenAI REST APIs so tests can substitute a fake. */
public interface OpenAiClient {

    ChatResult chat(List<ChatMessage> messages, double temperature, boolean jsonMode);

    EmbeddingResult embed(List<String> texts);

    TtsResult textToSpeech(String text);
}

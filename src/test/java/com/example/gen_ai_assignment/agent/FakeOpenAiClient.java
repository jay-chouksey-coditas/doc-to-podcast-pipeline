package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.openai.ChatMessage;
import com.example.gen_ai_assignment.openai.ChatResult;
import com.example.gen_ai_assignment.openai.EmbeddingResult;
import com.example.gen_ai_assignment.openai.OpenAiClient;
import com.example.gen_ai_assignment.openai.TtsResult;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Test double so agent behavior can be verified without calling the real OpenAI API. */
public class FakeOpenAiClient implements OpenAiClient {

    private final Deque<String> chatResponses = new ArrayDeque<>();

    public void enqueueChatResponse(String jsonContent) {
        chatResponses.add(jsonContent);
    }

    @Override
    public ChatResult chat(List<ChatMessage> messages, double temperature, boolean jsonMode) {
        String content = chatResponses.isEmpty() ? "{}" : chatResponses.poll();
        return new ChatResult(content, 10, 10, 1);
    }

    @Override
    public EmbeddingResult embed(List<String> texts) {
        return new EmbeddingResult(texts.stream().map(t -> new double[]{1.0, 0.0}).toList(), 5, 1);
    }

    @Override
    public TtsResult textToSpeech(String text) {
        return new TtsResult(new byte[]{1, 2, 3}, 1);
    }
}

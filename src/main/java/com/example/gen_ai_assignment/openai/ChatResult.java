package com.example.gen_ai_assignment.openai;

public record ChatResult(String content, int promptTokens, int completionTokens, long latencyMs) {
}

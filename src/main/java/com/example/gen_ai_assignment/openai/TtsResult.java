package com.example.gen_ai_assignment.openai;

public record TtsResult(byte[] audioBytes, long latencyMs) {
}

package com.example.gen_ai_assignment.openai;

import java.util.List;

public record EmbeddingResult(List<double[]> vectors, int totalTokens, long latencyMs) {
}

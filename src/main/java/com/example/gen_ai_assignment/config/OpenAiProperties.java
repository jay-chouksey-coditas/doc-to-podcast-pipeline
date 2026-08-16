package com.example.gen_ai_assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "openai")
public record OpenAiProperties(
        String apiKey,
        String baseUrl,
        String chatModel,
        String embeddingModel,
        String ttsModel,
        String ttsVoice,
        double planTemperature,
        double expandTemperature,
        double criticTemperature) {
}

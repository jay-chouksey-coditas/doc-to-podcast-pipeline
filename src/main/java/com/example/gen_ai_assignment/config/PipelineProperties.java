package com.example.gen_ai_assignment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pipeline")
public record PipelineProperties(
        int chunkSize,
        int chunkOverlap,
        int topK,
        int maxRevisionRounds,
        int maxToolIterations,
        String outputDir) {
}

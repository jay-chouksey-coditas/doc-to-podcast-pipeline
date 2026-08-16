package com.example.gen_ai_assignment.web;

public record GenerateRequest(String documentPath, String topic, Boolean confirmOverwrite) {

    public String topicOrDefault() {
        return (topic == null || topic.isBlank()) ? "the document's main ideas" : topic;
    }

    public boolean confirmOverwriteOrDefault() {
        return confirmOverwrite != null && confirmOverwrite;
    }
}

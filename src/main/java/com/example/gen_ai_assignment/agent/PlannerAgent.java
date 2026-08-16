package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.config.OpenAiProperties;
import com.example.gen_ai_assignment.openai.ChatMessage;
import com.example.gen_ai_assignment.openai.ChatResult;
import com.example.gen_ai_assignment.openai.OpenAiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Session 5 (plan-and-execute): produces an ordered outline before any
 * narration is written. Session 2: structured JSON output plus a one-shot
 * example so the model has a concrete pattern to follow.
 */
@Component
public class PlannerAgent {

    private static final String SYSTEM_PROMPT = """
            You are a podcast script planner. Given a document topic and a short preview of the \
            document, produce a JSON outline for a short (3-5 minute) narrated explainer.

            Return ONLY a JSON object of the form:
            {"sections": [{"title": "string", "goal": "one sentence describing what this section should cover"}]}

            Example, for a document about a team's on-call runbook:
            {"sections": [
              {"title": "Why this runbook exists", "goal": "Explain the incident that prompted writing it down"},
              {"title": "Escalation steps", "goal": "Walk through who gets paged and in what order"},
              {"title": "Closing the loop", "goal": "Describe how an incident is marked resolved"}
            ]}

            Produce 3 to 6 sections. Do not invent facts about the document — the outline only \
            names topics; the content itself will be added later strictly from retrieved context.
            """;

    private final OpenAiClient openAiClient;
    private final OpenAiProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PlannerAgent(OpenAiClient openAiClient, OpenAiProperties properties) {
        this.openAiClient = openAiClient;
        this.properties = properties;
    }

    public PlanOutcome plan(String topic, String documentPreview) {
        String userPrompt = "Topic/focus: " + topic + "\n\nDocument preview (first portion):\n" + documentPreview;

        List<ChatMessage> messages = List.of(
                ChatMessage.system(SYSTEM_PROMPT),
                ChatMessage.user(userPrompt));

        ChatResult result = openAiClient.chat(messages, properties.planTemperature(), true);

        List<PlanSection> sections = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(result.content());
            for (JsonNode node : root.path("sections")) {
                sections.add(new PlanSection(node.path("title").asText(""), node.path("goal").asText("")));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Planner did not return valid JSON: " + result.content(), e);
        }

        if (sections.isEmpty()) {
            throw new IllegalStateException("Planner returned an empty outline");
        }

        return new PlanOutcome(sections, result);
    }
}

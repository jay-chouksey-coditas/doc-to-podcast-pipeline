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
 * Session 5 (reflection/critic): reviews the assembled draft against the
 * source context it was built from and flags any claim the context doesn't
 * support, so the orchestrator can send flagged sections back for revision.
 */
@Component
public class CriticAgent {

    private static final String SYSTEM_PROMPT = """
            You are a fact-checking critic for a podcast script. You will be given the FULL DRAFT \
            (each section labelled) and the SOURCE CONTEXT the script is supposed to be grounded in.

            For each section, decide whether every claim in it is actually supported by the source \
            context. Flag a section if it states a fact, number, name, or claim that is not present \
            in the source context.

            Return ONLY a JSON object:
            {"flags": [{"title": "section title", "unsupportedClaim": "the specific unsupported claim, or empty string if none", "needsRevision": true|false}]}

            Include one entry per section, in the same order as the draft.
            """;

    private final OpenAiClient openAiClient;
    private final OpenAiProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CriticAgent(OpenAiClient openAiClient, OpenAiProperties properties) {
        this.openAiClient = openAiClient;
        this.properties = properties;
    }

    public CriticOutcome critique(List<ExpandedSection> draft, String sourceContext) {
        StringBuilder draftText = new StringBuilder();
        for (ExpandedSection section : draft) {
            draftText.append("### ").append(section.title()).append("\n").append(section.narration()).append("\n\n");
        }

        String userPrompt = "FULL DRAFT:\n" + draftText + "\nSOURCE CONTEXT:\n" + sourceContext;

        List<ChatMessage> messages = List.of(
                ChatMessage.system(SYSTEM_PROMPT),
                ChatMessage.user(userPrompt));

        ChatResult result = openAiClient.chat(messages, properties.criticTemperature(), true);

        List<SectionFlag> flags = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(result.content());
            for (JsonNode node : root.path("flags")) {
                flags.add(new SectionFlag(
                        node.path("title").asText(""),
                        node.path("unsupportedClaim").asText(""),
                        node.path("needsRevision").asBoolean(false)));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Critic did not return valid JSON: " + result.content(), e);
        }

        boolean anyNeedsRevision = flags.stream().anyMatch(SectionFlag::needsRevision);
        return new CriticOutcome(new CriticReport(flags, anyNeedsRevision), result);
    }
}

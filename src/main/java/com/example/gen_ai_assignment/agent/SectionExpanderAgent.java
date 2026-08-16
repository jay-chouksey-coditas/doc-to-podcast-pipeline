package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.config.OpenAiProperties;
import com.example.gen_ai_assignment.openai.ChatMessage;
import com.example.gen_ai_assignment.openai.ChatResult;
import com.example.gen_ai_assignment.openai.OpenAiClient;
import com.example.gen_ai_assignment.rag.ScoredChunk;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Expands one outline section into narration text, grounded strictly in
 * retrieved context (Session 3 RAG + the "grounded generation" requirement).
 */
@Component
public class SectionExpanderAgent {

    private static final String SYSTEM_PROMPT = """
            You write one section of a narrated podcast script. You MUST use only the facts in the \
            RETRIEVED CONTEXT block below — never invent details, numbers, names, or claims that \
            aren't there. If the retrieved context does not contain enough material for this \
            section's goal, write exactly: "I can't find this in the provided context for this \
            section." and nothing else.

            Return ONLY a JSON object: {"narration": "2-4 sentences of natural spoken narration"}.
            Write for the ear (short sentences, no bullet points, no markdown).
            """;

    private final OpenAiClient openAiClient;
    private final OpenAiProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SectionExpanderAgent(OpenAiClient openAiClient, OpenAiProperties properties) {
        this.openAiClient = openAiClient;
        this.properties = properties;
    }

    public ExpandOutcome expand(PlanSection section, List<ScoredChunk> retrieved) {
        return expand(section.title(), section.goal(), retrieved, null);
    }

    /** Used by the critic-driven revision pass; revisionNote carries the flagged issue. */
    public ExpandOutcome expand(String title, String goal, List<ScoredChunk> retrieved, String revisionNote) {
        StringBuilder context = new StringBuilder();
        List<String> chunkIds = retrieved.stream().map(sc -> sc.chunk().id()).toList();
        for (ScoredChunk sc : retrieved) {
            context.append("[").append(sc.chunk().id()).append("] ").append(sc.chunk().text()).append("\n\n");
        }

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("Section title: ").append(title).append("\n");
        userPrompt.append("Section goal: ").append(goal).append("\n\n");
        if (revisionNote != null && !revisionNote.isBlank()) {
            userPrompt.append("REVISION REQUIRED: a previous draft of this section made a claim the critic ")
                    .append("flagged as unsupported: \"").append(revisionNote)
                    .append("\". Rewrite the section removing or correcting that claim, still grounded only ")
                    .append("in the retrieved context below.\n\n");
        }
        userPrompt.append("RETRIEVED CONTEXT:\n").append(context);

        List<ChatMessage> messages = List.of(
                ChatMessage.system(SYSTEM_PROMPT),
                ChatMessage.user(userPrompt.toString()));

        ChatResult result = openAiClient.chat(messages, properties.expandTemperature(), true);

        String narration;
        try {
            JsonNode root = objectMapper.readTree(result.content());
            narration = root.path("narration").asText("");
        } catch (Exception e) {
            throw new IllegalStateException("Section expander did not return valid JSON: " + result.content(), e);
        }

        return new ExpandOutcome(new ExpandedSection(title, narration, chunkIds), result);
    }
}

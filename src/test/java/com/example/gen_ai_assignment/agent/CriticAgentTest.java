package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.config.OpenAiProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CriticAgentTest {

    private final OpenAiProperties properties =
            new OpenAiProperties("key", "url", "chat-model", "embed-model", "tts-model", "alloy", 0.3, 0.4, 0.0);

    @Test
    void flagsSectionWithUnsupportedClaim() {
        FakeOpenAiClient fake = new FakeOpenAiClient();
        fake.enqueueChatResponse("""
                {"flags": [
                  {"title": "Intro", "unsupportedClaim": "", "needsRevision": false},
                  {"title": "Details", "unsupportedClaim": "Claims revenue grew 40%%", "needsRevision": true}
                ]}
                """);
        CriticAgent agent = new CriticAgent(fake, properties);

        CriticOutcome outcome = agent.critique(
                List.of(new ExpandedSection("Intro", "text", List.of()),
                        new ExpandedSection("Details", "text", List.of())),
                "source context");

        assertTrue(outcome.report().anyNeedsRevision());
        assertEquals(2, outcome.report().flags().size());
        assertFalse(outcome.report().flags().get(0).needsRevision());
        assertTrue(outcome.report().flags().get(1).needsRevision());
    }

    @Test
    void noRevisionNeededWhenAllSupported() {
        FakeOpenAiClient fake = new FakeOpenAiClient();
        fake.enqueueChatResponse("""
                {"flags": [{"title": "Intro", "unsupportedClaim": "", "needsRevision": false}]}
                """);
        CriticAgent agent = new CriticAgent(fake, properties);

        CriticOutcome outcome = agent.critique(List.of(new ExpandedSection("Intro", "text", List.of())), "ctx");

        assertFalse(outcome.report().anyNeedsRevision());
    }
}

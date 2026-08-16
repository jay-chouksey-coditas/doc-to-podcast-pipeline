package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.config.OpenAiProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlannerAgentTest {

    private final OpenAiProperties properties =
            new OpenAiProperties("key", "url", "chat-model", "embed-model", "tts-model", "alloy", 0.3, 0.4, 0.0);

    @Test
    void parsesOutlineFromJsonResponse() {
        FakeOpenAiClient fake = new FakeOpenAiClient();
        fake.enqueueChatResponse("""
                {"sections": [
                  {"title": "Intro", "goal": "Explain the topic"},
                  {"title": "Details", "goal": "Cover the key points"}
                ]}
                """);
        PlannerAgent agent = new PlannerAgent(fake, properties);

        PlanOutcome outcome = agent.plan("test topic", "some document preview text");

        assertEquals(2, outcome.sections().size());
        assertEquals("Intro", outcome.sections().get(0).title());
        assertEquals("Cover the key points", outcome.sections().get(1).goal());
    }

    @Test
    void throwsOnEmptyOutline() {
        FakeOpenAiClient fake = new FakeOpenAiClient();
        fake.enqueueChatResponse("{\"sections\": []}");
        PlannerAgent agent = new PlannerAgent(fake, properties);

        assertThrows(IllegalStateException.class, () -> agent.plan("topic", "preview"));
    }

    @Test
    void throwsOnMalformedJson() {
        FakeOpenAiClient fake = new FakeOpenAiClient();
        fake.enqueueChatResponse("not json");
        PlannerAgent agent = new PlannerAgent(fake, properties);

        assertThrows(IllegalStateException.class, () -> agent.plan("topic", "preview"));
    }
}

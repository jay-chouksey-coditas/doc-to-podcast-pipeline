package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.openai.ChatResult;

public record ExpandOutcome(ExpandedSection section, ChatResult chatResult) {
}

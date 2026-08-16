package com.example.gen_ai_assignment.agent;

import com.example.gen_ai_assignment.openai.ChatResult;

import java.util.List;

public record PlanOutcome(List<PlanSection> sections, ChatResult chatResult) {
}

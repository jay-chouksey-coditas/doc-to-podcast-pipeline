package com.example.gen_ai_assignment.agent;

import java.util.List;

public record CriticReport(List<SectionFlag> flags, boolean anyNeedsRevision) {
}

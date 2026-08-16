package com.example.gen_ai_assignment.mcp;

public record ActionResult(
        boolean success,
        boolean confirmationRequired,
        String message,
        String transcriptPath,
        String audioPath) {
}

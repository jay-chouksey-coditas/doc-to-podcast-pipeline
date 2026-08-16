package com.example.gen_ai_assignment.logging;

public record TimedResult<T>(T value, long ms) {
}

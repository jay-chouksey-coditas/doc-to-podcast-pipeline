package com.example.gen_ai_assignment.logging;

import java.util.function.Supplier;

/** Session 1/7: measure each stage explicitly rather than guessing at cost. */
public final class StageTimer {

    private StageTimer() {
    }

    public static <T> TimedResult<T> time(Supplier<T> work) {
        long start = System.currentTimeMillis();
        T value = work.get();
        long elapsed = System.currentTimeMillis() - start;
        return new TimedResult<>(value, elapsed);
    }
}

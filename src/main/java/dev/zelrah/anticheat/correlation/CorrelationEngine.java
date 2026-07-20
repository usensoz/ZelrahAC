package dev.zelrah.anticheat.correlation;

import dev.zelrah.anticheat.check.CheckCategory;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CorrelationEngine {
    private final Deque<Signal> signals = new ArrayDeque<>();

    public synchronized double record(CheckCategory category, String checkKey, long nowNanos) {
        long cutoff = nowNanos - 5_000_000_000L;
        while (!signals.isEmpty() && signals.peekFirst().nanoTime < cutoff) signals.removeFirst();
        int distinctCategories = 0;
        boolean movement = false, combat = false, player = false;
        for (Signal signal : signals) {
            if (signal.checkKey.equals(checkKey)) continue;
            switch (signal.category) {
                case MOVEMENT -> movement = true;
                case COMBAT -> combat = true;
                case PLAYER -> player = true;
            }
        }
        if (movement) distinctCategories++;
        if (combat) distinctCategories++;
        if (player) distinctCategories++;
        signals.addLast(new Signal(category, checkKey, nowNanos));
        return distinctCategories == 0 ? 0.0 : distinctCategories * 1.5;
    }

    private record Signal(CheckCategory category, String checkKey, long nanoTime) {
    }
}

package dev.zelrah.anticheat.metrics;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class CheckProfiler {
    private final Map<String, Timing> timings = new ConcurrentHashMap<>();

    public void record(String check, long nanos) {
        recordSample(check, nanos, 1);
    }

    public void recordSample(String check, long nanos, int representedCalls) {
        Timing timing = timings.computeIfAbsent(check, ignored -> new Timing());
        int calls = Math.max(1, representedCalls);
        timing.calls.add(calls);
        timing.nanos.add(nanos * calls);
        timing.maximum.accumulateAndGet(nanos, Math::max);
    }

    public Map<String, TimingSnapshot> snapshot() {
        Map<String, TimingSnapshot> copy = new java.util.TreeMap<>();
        timings.forEach((key, timing) -> {
            long calls = timing.calls.sum();
            long nanos = timing.nanos.sum();
            copy.put(key, new TimingSnapshot(calls, nanos, calls == 0 ? 0 : nanos / calls, timing.maximum.get()));
        });
        return Map.copyOf(copy);
    }

    private static final class Timing {
        private final LongAdder calls = new LongAdder();
        private final LongAdder nanos = new LongAdder();
        private final java.util.concurrent.atomic.AtomicLong maximum = new java.util.concurrent.atomic.AtomicLong();
    }

    public record TimingSnapshot(long calls, long totalNanos, long averageNanos, long maximumNanos) {
    }
}

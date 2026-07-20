package dev.zelrah.anticheat.processor;

public final class CollisionProcessor {
    private volatile EnvironmentState state = EnvironmentState.SAFE_DEFAULT;
    private volatile long updatedNanos;

    public EnvironmentState current() {
        return state;
    }

    public void update(EnvironmentState state) {
        this.state = state == null ? EnvironmentState.SAFE_DEFAULT : state;
        this.updatedNanos = System.nanoTime();
    }

    public boolean fresh(long now, long maximumAgeMillis) {
        long updated = updatedNanos;
        return updated != 0 && now >= updated && now - updated <= maximumAgeMillis * 1_000_000L;
    }
}

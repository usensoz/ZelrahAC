package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.util.MathUtil;

import java.util.Arrays;

public final class CombatProcessor {
    private static final int INTERVAL_WINDOW = 80;
    private static final int ENTROPY_BUCKETS = 16;
    private final double[] intervalsMillis = new double[INTERVAL_WINDOW];
    private final int[] entropyBuckets = new int[ENTROPY_BUCKETS];
    private int cursor;
    private int samples;
    private int movementPacketsSinceAttack;
    private int rotationPacketsSinceAttack;
    private int lastTarget = -1;
    private long lastAttackNanos;
    private long lastSwingNanos;
    private long lastMovementNanos;
    private long lastTargetSwitchNanos;
    private double rotationTravelSinceAttack;
    private CombatSnapshot current = CombatSnapshot.ZERO;

    public void process(PacketFrame frame) {
        process(frame, RotationSnapshot.ZERO);
    }

    public void process(PacketFrame frame, RotationSnapshot rotation) {
        if (frame.isMovement()) {
            lastMovementNanos = frame.nanoTime();
            movementPacketsSinceAttack++;
            if (frame.movement().rotationChanged()) {
                rotationPacketsSinceAttack++;
                rotationTravelSinceAttack += Math.hypot(rotation.deltaYaw(), rotation.deltaPitch());
            }
            return;
        }
        if (frame.kind() == PacketKind.SWING) {
            lastSwingNanos = frame.nanoTime();
            return;
        }
        if (frame.kind() != PacketKind.ATTACK) return;
        long now = frame.nanoTime();
        long interval = lastAttackNanos == 0 ? 0 : now - lastAttackNanos;
        if (interval > 0 && interval < 2_000_000_000L) {
            intervalsMillis[cursor] = interval / 1_000_000.0;
            cursor = (cursor + 1) % intervalsMillis.length;
            if (samples < intervalsMillis.length) samples++;
        }
        double mean = MathUtil.mean(intervalsMillis, samples);
        double variance = MathUtil.variance(intervalsMillis, samples, mean);
        double stdDev = Math.sqrt(variance);
        double kurtosis = MathUtil.kurtosis(intervalsMillis, samples, mean, variance);
        double repetition = repetitionScore();
        double entropy = entropyScore();
        double pattern = periodicityScore(mean);
        int attacksThisTick = interval > 0 && interval < 50_000_000L ? current.attacksThisTick() + 1 : 1;
        double swingDelay = lastSwingNanos == 0 ? -1.0 : (now - lastSwingNanos) / 1_000_000.0;
        boolean swung = swingDelay >= 0.0 && swingDelay < 150.0;
        int target = frame.action().entityId();
        boolean targetChanged = lastTarget != -1 && lastTarget != target;
        double switchInterval = targetChanged && lastTargetSwitchNanos != 0
                ? (now - lastTargetSwitchNanos) / 1_000_000.0 : 0.0;
        if (targetChanged) lastTargetSwitchNanos = now;
        double movementSilence = lastMovementNanos == 0 ? 0.0 : (now - lastMovementNanos) / 1_000_000.0;
        current = new CombatSnapshot(now, lastSwingNanos, target, lastTarget, targetChanged,
                attacksThisTick, swung, mean <= 0 ? 0 : 1000.0 / mean, stdDev, kurtosis, repetition,
                samples, entropy, pattern, interval <= 0 ? 0.0 : interval / 1_000_000.0, swingDelay,
                movementPacketsSinceAttack, rotationPacketsSinceAttack, rotationTravelSinceAttack,
                movementSilence, switchInterval);
        lastAttackNanos = now;
        lastTarget = target;
        movementPacketsSinceAttack = 0;
        rotationPacketsSinceAttack = 0;
        rotationTravelSinceAttack = 0.0;
    }

    private double repetitionScore() {
        if (samples < 2) return 0.0;
        int repeats = 0;
        double previous = chronological(0);
        for (int i = 1; i < samples; i++) {
            double next = chronological(i);
            if (Math.abs(next - previous) < 1.0) repeats++;
            previous = next;
        }
        return repeats / (double) (samples - 1);
    }

    private double entropyScore() {
        if (samples < 2) return 1.0;
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < samples; i++) {
            double value = chronological(i);
            minimum = Math.min(minimum, value);
            maximum = Math.max(maximum, value);
        }
        Arrays.fill(entropyBuckets, 0);
        double width = Math.max(1.5, (maximum - minimum) / (ENTROPY_BUCKETS - 1));
        for (int i = 0; i < samples; i++) {
            int bucket = (int) ((chronological(i) - minimum) / width);
            entropyBuckets[Math.min(ENTROPY_BUCKETS - 1, Math.max(0, bucket))]++;
        }
        double entropy = 0.0;
        int occupied = 0;
        for (int count : entropyBuckets) {
            if (count == 0) continue;
            occupied++;
            double probability = count / (double) samples;
            entropy -= probability * Math.log(probability);
        }
        if (occupied <= 1) return 0.0;
        return MathUtil.clamp(entropy / Math.log(Math.min(samples, ENTROPY_BUCKETS)), 0.0, 1.0);
    }

    private double periodicityScore(double mean) {
        if (samples < 12) return 0.0;
        double tolerance = Math.max(1.25, mean * 0.0125);
        double best = 0.0;
        int maximumLag = Math.min(8, samples / 3);
        for (int lag = 2; lag <= maximumLag; lag++) {
            int matches = 0;
            int comparisons = samples - lag;
            for (int i = lag; i < samples; i++) {
                if (Math.abs(chronological(i) - chronological(i - lag)) <= tolerance) matches++;
            }
            best = Math.max(best, matches / (double) comparisons);
        }
        return best;
    }

    private double chronological(int index) {
        int start = samples == intervalsMillis.length ? cursor : 0;
        return intervalsMillis[(start + index) % intervalsMillis.length];
    }

    public CombatSnapshot current() {
        return current;
    }
}

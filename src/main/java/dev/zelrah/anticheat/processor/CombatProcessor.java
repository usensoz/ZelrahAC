package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.util.MathUtil;

public final class CombatProcessor {
    private final double[] intervalsMillis = new double[80];
    private int cursor;
    private int samples;
    private CombatSnapshot current = CombatSnapshot.ZERO;

    public void process(PacketFrame frame) {
        if (frame.kind() == PacketKind.SWING) {
            current = new CombatSnapshot(current.lastAttackNanos(), frame.nanoTime(), current.targetId(),
                    current.attacksThisTick(), current.swungBeforeAttack(), current.cps(), current.intervalStdDev(),
                    current.intervalKurtosis(), current.intervalRepetition());
            return;
        }
        if (frame.kind() != PacketKind.ATTACK) return;
        long interval = current.lastAttackNanos() == 0 ? 0 : frame.nanoTime() - current.lastAttackNanos();
        if (interval > 0 && interval < 2_000_000_000L) {
            intervalsMillis[cursor] = interval / 1_000_000.0;
            cursor = (cursor + 1) % intervalsMillis.length;
            if (samples < intervalsMillis.length) samples++;
        }
        double mean = MathUtil.mean(intervalsMillis, samples);
        double variance = MathUtil.variance(intervalsMillis, samples, mean);
        double stdDev = Math.sqrt(variance);
        double kurtosis = MathUtil.kurtosis(intervalsMillis, samples, mean, variance);
        int repeats = 0;
        for (int i = 1; i < samples; i++) if (Math.abs(intervalsMillis[i] - intervalsMillis[i - 1]) < 1.0) repeats++;
        double repetition = samples < 2 ? 0.0 : repeats / (double) (samples - 1);
        int attacksThisTick = interval > 0 && interval < 50_000_000L ? current.attacksThisTick() + 1 : 1;
        boolean swung = frame.nanoTime() - current.lastSwingNanos() < 150_000_000L;
        current = new CombatSnapshot(frame.nanoTime(), current.lastSwingNanos(), frame.action().entityId(),
                attacksThisTick, swung, mean <= 0 ? 0 : 1000.0 / mean, stdDev, kurtosis, repetition);
    }

    public CombatSnapshot current() {
        return current;
    }
}

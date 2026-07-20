package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.util.MathUtil;

public final class RotationProcessor {
    private final double[] deltas = new double[40];
    private int cursor;
    private int samples;
    private RotationSnapshot current = RotationSnapshot.ZERO;

    public void process(PacketFrame frame) {
        if (!frame.isMovement() || !frame.movement().rotationChanged()) return;
        float yaw = frame.movement().yaw();
        float pitch = frame.movement().pitch();
        float deltaYaw = Math.abs(MathUtil.wrapDegrees(yaw - current.yaw()));
        float deltaPitch = Math.abs(pitch - current.pitch());
        float accelYaw = Math.abs(deltaYaw - current.deltaYaw());
        float accelPitch = Math.abs(deltaPitch - current.deltaPitch());
        double gcd = MathUtil.gcd(deltaYaw, current.deltaYaw());
        double sensitivity = estimateSensitivity(gcd);
        deltas[cursor] = deltaYaw;
        cursor = (cursor + 1) % deltas.length;
        if (samples < deltas.length) samples++;
        double mean = MathUtil.mean(deltas, samples);
        double variance = MathUtil.variance(deltas, samples, mean);
        boolean cinematic = samples > 12 && accelYaw < 0.08 && variance > 0.2 && deltaYaw > 0.05;
        current = new RotationSnapshot(yaw, pitch, deltaYaw, deltaPitch, accelYaw, accelPitch,
                gcd, sensitivity, cinematic, variance);
    }

    private static double estimateSensitivity(double gcd) {
        if (gcd <= 1.0E-5 || gcd > 5.0) return -1.0;
        double f = Math.cbrt(gcd / 1.2);
        return MathUtil.clamp((f - 0.2) / 0.6, 0.0, 1.0);
    }

    public RotationSnapshot current() {
        return current;
    }
}

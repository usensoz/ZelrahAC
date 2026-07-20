package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.Vec3;

public record MovementSnapshot(long nanoTime, Vec3 from, Vec3 to, Vec3 delta, Vec3 predicted,
                               double predictionError, double horizontal, double vertical,
                               boolean clientGround, boolean previousClientGround, int airTicks,
                               int groundTicks) {
    public static final MovementSnapshot ZERO = new MovementSnapshot(0L, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO,
            Vec3.ZERO, 0.0, 0.0, 0.0, true, true, 0, 1);
}

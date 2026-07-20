package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.Vec3;

public record VelocitySnapshot(Vec3 expected, long appliedNanos, int ticks, double horizontalRatio,
                               double verticalRatio, boolean active, boolean explosion) {
    public static final VelocitySnapshot NONE = new VelocitySnapshot(Vec3.ZERO, 0, 0, 1, 1, false, false);
}

package dev.zelrah.anticheat.packet;

public record MovementData(Vec3 position, float yaw, float pitch, boolean positionChanged,
                           boolean rotationChanged, boolean onGround) {
    public static MovementData flying(boolean onGround) {
        return new MovementData(Vec3.ZERO, 0.0F, 0.0F, false, false, onGround);
    }
}

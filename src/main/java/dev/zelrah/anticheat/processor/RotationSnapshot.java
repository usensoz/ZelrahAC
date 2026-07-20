package dev.zelrah.anticheat.processor;

public record RotationSnapshot(float yaw, float pitch, float deltaYaw, float deltaPitch,
                               float accelerationYaw, float accelerationPitch, double gcd,
                               double sensitivity, boolean cinematic, double variance) {
    public static final RotationSnapshot ZERO = new RotationSnapshot(0, 0, 0, 0, 0, 0, 0, -1, false, 0);
}

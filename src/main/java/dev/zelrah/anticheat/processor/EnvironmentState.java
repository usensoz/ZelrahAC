package dev.zelrah.anticheat.processor;

public record EnvironmentState(
        boolean chunkLoaded,
        boolean groundNear,
        boolean liquid,
        boolean water,
        boolean lava,
        boolean web,
        boolean climbable,
        boolean ice,
        boolean slime,
        boolean honey,
        boolean piston,
        boolean vehicle,
        boolean elytra,
        boolean riptide,
        boolean bedrock,
        boolean horizontalCollision,
        boolean insideSolid,
        int speedAmplifier,
        int jumpAmplifier,
        int regenerationAmplifier,
        double movementAttribute
) {
    public static final EnvironmentState SAFE_DEFAULT = new EnvironmentState(
            false, true, false, false, false, false, false, false, false, false,
            false, false, false, false, false, false, false, 0, 0, 0, 0.1
    );

    public boolean unstableMovement() {
        return !chunkLoaded || liquid || web || climbable || ice || slime || honey || piston || vehicle || elytra || riptide;
    }
}

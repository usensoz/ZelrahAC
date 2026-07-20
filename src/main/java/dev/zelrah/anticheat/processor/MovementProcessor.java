package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.MovementData;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.Vec3;

public final class MovementProcessor {
    private final PredictionEngine predictionEngine = new PredictionEngine();
    private MovementSnapshot current = MovementSnapshot.ZERO;
    private MovementSnapshot previous = MovementSnapshot.ZERO;
    private Vec3 lastPosition = Vec3.ZERO;
    private boolean initialized;

    public void process(PacketFrame frame, EnvironmentState environment) {
        if (!frame.isMovement()) return;
        MovementData movement = frame.movement();
        Vec3 to = movement.positionChanged() ? movement.position() : lastPosition;
        if (!initialized) {
            initialized = true;
            lastPosition = to;
            previous = current;
            current = new MovementSnapshot(frame.nanoTime(), to, to, Vec3.ZERO, to, 0.0, 0.0, 0.0,
                    movement.onGround(), movement.onGround(), movement.onGround() ? 0 : 1, movement.onGround() ? 1 : 0);
            return;
        }
        Vec3 from = lastPosition;
        Vec3 delta = to.subtract(from);
        Vec3 predicted = predictionEngine.predict(current, environment);
        int airTicks = movement.onGround() ? 0 : current.airTicks() + 1;
        int groundTicks = movement.onGround() ? current.groundTicks() + 1 : 0;
        previous = current;
        current = new MovementSnapshot(frame.nanoTime(), from, to, delta, predicted,
                Math.sqrt(predicted.distanceSquared(to)), delta.horizontalLength(), delta.y(),
                movement.onGround(), current.clientGround(), airTicks, groundTicks);
        lastPosition = to;
    }

    public MovementSnapshot current() {
        return current;
    }

    public MovementSnapshot previous() {
        return previous;
    }

    public void teleport(Vec3 position) {
        lastPosition = position;
        initialized = true;
        previous = current;
        current = new MovementSnapshot(System.nanoTime(), position, position, Vec3.ZERO, position, 0.0,
                0.0, 0.0, true, true, 0, 1);
    }
}

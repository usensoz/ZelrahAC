package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.packet.Vec3;

public final class VelocityProcessor {
    private VelocitySnapshot current = VelocitySnapshot.NONE;

    public void process(PacketFrame frame, MovementSnapshot movement) {
        if (frame.kind() == PacketKind.SERVER_VELOCITY || frame.kind() == PacketKind.SERVER_EXPLOSION) {
            current = new VelocitySnapshot(frame.velocity(), frame.nanoTime(), 0, 1.0, 1.0, true,
                    frame.kind() == PacketKind.SERVER_EXPLOSION);
            return;
        }
        if (!frame.isMovement() || !current.active()) return;
        int ticks = current.ticks() + 1;
        Vec3 expected = current.expected();
        double horizontalExpected = Math.max(0.001, expected.horizontalLength() * Math.pow(0.91, Math.max(0, ticks - 1)));
        double verticalExpected = Math.max(0.001, Math.abs(expected.y()));
        double horizontalRatio = movement.horizontal() / horizontalExpected;
        double verticalRatio = Math.abs(movement.vertical()) / verticalExpected;
        current = new VelocitySnapshot(expected, current.appliedNanos(), ticks, horizontalRatio, verticalRatio,
                ticks <= 8, current.explosion());
    }

    public VelocitySnapshot current() {
        return current;
    }
}

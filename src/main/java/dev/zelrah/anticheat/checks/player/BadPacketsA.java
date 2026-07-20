package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class BadPacketsA extends AbstractCheck {
    public BadPacketsA() { super("BadPackets", "A", CheckCategory.PLAYER, "Malformed movement or action packet values"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        boolean invalidRotation = frame.isMovement() && frame.movement().rotationChanged()
                && (!Float.isFinite(frame.movement().yaw()) || !Float.isFinite(frame.movement().pitch())
                || Math.abs(frame.movement().pitch()) > 90.0001F);
        boolean invalidAction = frame.action().face() < -1 || frame.action().face() > 5;
        return invalidRotation || invalidAction ? fail(10.0, 100, "malformed rotation or block face") : pass();
    }
}

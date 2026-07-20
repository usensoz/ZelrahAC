package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class InvalidMoveA extends AbstractCheck {
    public InvalidMoveA() { super("InvalidMove", "A", CheckCategory.MOVEMENT, "Non-finite or protocol-invalid movement"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!frame.isMovement() || !frame.movement().positionChanged()) return pass();
        boolean invalid = !frame.movement().position().finite() || Math.abs(frame.movement().position().x()) > 3.0E7
                || Math.abs(frame.movement().position().z()) > 3.0E7 || Math.abs(c.movement().vertical()) > 100.0;
        return invalid ? fail(10.0, 100, "invalid position bounds or non-finite coordinate") : pass();
    }
}

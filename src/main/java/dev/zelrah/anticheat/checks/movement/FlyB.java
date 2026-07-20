package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class FlyB extends AbstractCheck {
    public FlyB() { super("Fly", "B", CheckCategory.MOVEMENT, "Gravity sequence mismatch"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c) || c.movement().airTicks() < 5) return pass();
        double expected = (c.session().movement().previous().vertical() - 0.08) * 0.98;
        double difference = Math.abs(c.movement().vertical() - expected);
        return difference > 0.11 ? fail(0.7, (int) Math.min(94, 52 + difference * 150),
                CheckUtil.values("vertical", c.movement().vertical(), "expected", expected)) : pass();
    }
}

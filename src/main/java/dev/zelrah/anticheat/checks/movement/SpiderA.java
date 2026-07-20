package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class SpiderA extends AbstractCheck {
    public SpiderA() { super("Spider", "A", CheckCategory.MOVEMENT, "Repeated vertical wall climbing"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || c.environment().climbable() || c.environment().piston()) return pass();
        double y = c.movement().vertical();
        return c.environment().horizontalCollision() && c.movement().airTicks() > 5 && y > 0.18 && y < 0.45
                ? fail(0.75, 74, CheckUtil.values("vertical", y, "airTicks", c.movement().airTicks())) : pass();
    }
}

package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class VelocityA extends AbstractCheck {
    public VelocityA() { super("Velocity", "A", CheckCategory.COMBAT, "Horizontal server velocity response deficit"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!frame.isMovement() || !c.velocity().active() || c.velocity().ticks() < 2 || c.velocity().ticks() > 5
                || c.environment().unstableMovement() || c.velocity().explosion()) return pass();
        return c.velocity().horizontalRatio() < 0.28
                ? fail(0.55, 64, CheckUtil.values("ratio", c.velocity().horizontalRatio(), "tick", c.velocity().ticks())) : pass();
    }
}

package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class JesusA extends AbstractCheck {
    public JesusA() { super("Jesus", "A", CheckCategory.MOVEMENT, "Stable unsupported motion on liquid"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !c.environment().liquid() || c.environment().vehicle()) return pass();
        double vertical = Math.abs(c.movement().vertical());
        return c.movement().horizontal() > 0.16 && vertical < 0.006 && c.movement().airTicks() > 5
                ? fail(0.7, 69, CheckUtil.values("horizontal", c.movement().horizontal(), "vertical", vertical)) : pass();
    }
}

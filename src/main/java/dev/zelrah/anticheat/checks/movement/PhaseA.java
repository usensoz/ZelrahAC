package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class PhaseA extends AbstractCheck {
    public PhaseA() { super("Phase", "A", CheckCategory.MOVEMENT, "Movement while intersecting solid blocks"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || c.environment().piston()) return pass();
        return c.environment().insideSolid() && c.movement().horizontal() > 0.12
                ? fail(0.8, 72, CheckUtil.values("horizontal", c.movement().horizontal(), "vertical", c.movement().vertical())) : pass();
    }
}

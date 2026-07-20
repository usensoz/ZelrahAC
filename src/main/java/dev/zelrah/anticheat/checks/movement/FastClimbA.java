package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class FastClimbA extends AbstractCheck {
    public FastClimbA() { super("FastClimb", "A", CheckCategory.MOVEMENT, "Excess climbable ascent speed"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !c.environment().climbable()) return pass();
        return c.movement().vertical() > 0.32
                ? fail(0.9, 82, CheckUtil.values("vertical", c.movement().vertical(), "horizontal", c.movement().horizontal())) : pass();
    }
}

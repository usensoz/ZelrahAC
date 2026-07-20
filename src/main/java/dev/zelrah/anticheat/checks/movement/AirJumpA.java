package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AirJumpA extends AbstractCheck {
    public AirJumpA() { super("AirJump", "A", CheckCategory.MOVEMENT, "Unexpected upward impulse while airborne"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c) || c.movement().airTicks() < 4) return pass();
        double previous = c.session().movement().previous().vertical();
        return c.movement().vertical() > 0.32 && previous < 0.08
                ? fail(1.4, 91, CheckUtil.values("vertical", c.movement().vertical(), "previous", previous)) : pass();
    }
}

package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class SpeedA extends AbstractCheck {
    public SpeedA() { super("Speed", "A", CheckCategory.MOVEMENT, "Excess horizontal displacement"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c)) return pass();
        double allowed = CheckUtil.allowedHorizontal(c);
        double excess = c.movement().horizontal() - allowed;
        return excess > 0.035 ? fail(0.8 + excess * 3.0, (int) Math.min(98, 55 + excess * 100),
                CheckUtil.values("horizontal", c.movement().horizontal(), "allowed", allowed)) : pass();
    }
}

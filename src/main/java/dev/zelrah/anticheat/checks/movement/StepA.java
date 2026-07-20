package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class StepA extends AbstractCheck {
    public StepA() { super("Step", "A", CheckCategory.MOVEMENT, "Unnatural single-tick ledge ascent"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c)) return pass();
        double y = c.movement().vertical();
        return c.movement().previousClientGround() && y > 0.6 && y < 1.5
                ? fail(1.1, 86, CheckUtil.values("vertical", y, "horizontal", c.movement().horizontal())) : pass();
    }
}

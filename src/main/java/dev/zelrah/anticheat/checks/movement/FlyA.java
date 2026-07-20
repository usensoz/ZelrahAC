package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class FlyA extends AbstractCheck {
    public FlyA() { super("Fly", "A", CheckCategory.MOVEMENT, "Sustained airborne hovering"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c)) return pass();
        double vertical = Math.abs(c.movement().vertical());
        return c.movement().airTicks() > 10 && vertical < 0.003 && !c.environment().groundNear()
                ? fail(1.0, 82, CheckUtil.values("vertical", vertical, "airTicks", c.movement().airTicks())) : pass();
    }
}

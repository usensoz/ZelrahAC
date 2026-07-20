package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class CriticalsA extends AbstractCheck {
    public CriticalsA() { super("Criticals", "A", CheckCategory.COMBAT, "Invalid micro-jump critical sequence"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.environment().liquid() || c.environment().climbable()) return pass();
        double y = c.movement().vertical();
        boolean micro = !c.movement().clientGround() && Math.abs(y) > 0.0 && Math.abs(y) < 0.005;
        return micro && c.movement().airTicks() <= 2
                ? fail(0.5, 57, CheckUtil.values("vertical", y, "airTicks", c.movement().airTicks())) : pass();
    }
}

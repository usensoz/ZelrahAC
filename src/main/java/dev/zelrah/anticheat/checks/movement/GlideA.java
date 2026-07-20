package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class GlideA extends AbstractCheck {
    public GlideA() { super("Glide", "A", CheckCategory.MOVEMENT, "Fall speed below legitimate gravity curve"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c) || c.movement().airTicks() < 12) return pass();
        double y = c.movement().vertical();
        return y < -0.01 && y > -0.12 ? fail(0.55, 62, CheckUtil.values("vertical", y, "airTicks", c.movement().airTicks())) : pass();
    }
}

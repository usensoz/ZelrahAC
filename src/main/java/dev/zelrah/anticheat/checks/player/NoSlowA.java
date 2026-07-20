package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class NoSlowA extends AbstractCheck {
    public NoSlowA() { super("NoSlow", "A", CheckCategory.PLAYER, "Missing item-use movement slowdown"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !c.action().usingItem() || c.environment().unstableMovement()) return pass();
        double allowed = CheckUtil.allowedHorizontal(c) * 0.55;
        return c.movement().horizontal() > allowed + 0.04
                ? fail(0.45, 56, CheckUtil.values("speed", c.movement().horizontal(), "allowed", allowed)) : pass();
    }
}

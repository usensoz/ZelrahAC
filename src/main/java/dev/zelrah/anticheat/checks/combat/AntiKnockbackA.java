package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AntiKnockbackA extends AbstractCheck {
    public AntiKnockbackA() { super("AntiKnockback", "A", CheckCategory.COMBAT, "Combined horizontal and vertical velocity cancellation"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!frame.isMovement() || !c.velocity().active() || c.velocity().ticks() != 3
                || c.environment().unstableMovement() || c.velocity().explosion()) return pass();
        double combined = c.velocity().horizontalRatio() * 0.7 + c.velocity().verticalRatio() * 0.3;
        return combined < 0.22 ? fail(0.9, 79, CheckUtil.values("combined", combined, "horizontal", c.velocity().horizontalRatio())) : pass();
    }
}

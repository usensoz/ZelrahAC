package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class NoFallA extends AbstractCheck {
    public NoFallA() { super("NoFall", "A", CheckCategory.MOVEMENT, "Client ground claim during unsupported fall"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c)) return pass();
        return c.movement().clientGround() && !c.environment().groundNear() && c.movement().vertical() < -0.18
                ? fail(0.9, 78, CheckUtil.values("vertical", c.movement().vertical(), "airTicks", c.movement().airTicks())) : pass();
    }
}

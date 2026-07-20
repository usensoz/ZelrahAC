package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class ElytraA extends AbstractCheck {
    private int elytraTicks;
    public ElytraA() { super("Elytra", "A", CheckCategory.MOVEMENT, "Impossible elytra acceleration or ascent"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !c.environment().elytra() || c.environment().riptide()) {
            elytraTicks = 0;
            return pass();
        }
        if (++elytraTicks <= 5) return pass();
        double previous = c.session().movement().previous().horizontal();
        double acceleration = c.movement().horizontal() - previous;
        return c.movement().horizontal() > 4.2 || acceleration > 1.2 || c.movement().vertical() > 1.0
                ? fail(0.9, 80, CheckUtil.values("speed", c.movement().horizontal(), "acceleration", acceleration)) : pass();
    }
}

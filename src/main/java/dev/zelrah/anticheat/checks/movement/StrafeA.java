package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.processor.MovementSnapshot;

public final class StrafeA extends AbstractCheck {
    public StrafeA() { super("Strafe", "A", CheckCategory.MOVEMENT, "Airborne direction reversal without momentum"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c) || c.movement().airTicks() < 4) return pass();
        MovementSnapshot previous = c.session().movement().previous();
        double dot = previous.delta().x() * c.movement().delta().x() + previous.delta().z() * c.movement().delta().z();
        return dot < -0.045 && c.movement().horizontal() > 0.24
                ? fail(0.6, 66, CheckUtil.values("dot", dot, "speed", c.movement().horizontal())) : pass();
    }
}

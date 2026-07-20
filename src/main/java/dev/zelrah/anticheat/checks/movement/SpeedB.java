package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class SpeedB extends AbstractCheck {
    public SpeedB() { super("Speed", "B", CheckCategory.MOVEMENT, "Prediction residual with horizontal excess"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !CheckUtil.cleanMovement(c) || c.movement().airTicks() < 3) return pass();
        double error = c.movement().predictionError();
        return error > 0.22 && c.movement().horizontal() > CheckUtil.allowedHorizontal(c) * 0.85
                ? fail(0.65, (int) Math.min(92, 45 + error * 80), CheckUtil.values("error", error, "motion", c.movement().horizontal())) : pass();
    }
}

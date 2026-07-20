package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class KeepSprintA extends AbstractCheck {
    private double attackSpeed;
    private int ticks;
    public KeepSprintA() { super("KeepSprint", "A", CheckCategory.COMBAT, "Missing post-hit sprint slowdown"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() == PacketKind.ATTACK) { attackSpeed = c.movement().horizontal(); ticks = 0; return pass(); }
        if (!frame.isMovement() || attackSpeed < 0.2 || c.environment().unstableMovement()) return pass();
        ticks++;
        if (ticks != 1) return pass();
        double ratio = c.movement().horizontal() / attackSpeed;
        attackSpeed = 0.0;
        return ratio > 1.04 && c.action().sprinting()
                ? fail(0.35, 50, CheckUtil.values("ratio", ratio, "speed", c.movement().horizontal())) : pass();
    }
}

package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AutoClickerA extends AbstractCheck {
    public AutoClickerA() { super("AutoClicker", "A", CheckCategory.COMBAT, "Low-variance click interval distribution"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.combat().cps() < 8.0) return pass();
        boolean machineLike = c.combat().intervalStdDev() < 2.2 && c.combat().intervalRepetition() > 0.72;
        return machineLike ? fail(0.35, 54, CheckUtil.values("stddev", c.combat().intervalStdDev(),
                "repeat", c.combat().intervalRepetition())) : pass();
    }
}

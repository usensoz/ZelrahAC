package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AutoClickerB extends AbstractCheck {
    public AutoClickerB() { super("AutoClicker", "B", CheckCategory.COMBAT, "Long-window distribution shape anomaly"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.combat().cps() < 10.0) return pass();
        double kurtosis = c.combat().intervalKurtosis();
        return kurtosis > 8.0 && c.combat().intervalStdDev() < 8.0
                ? fail(0.3, 52, CheckUtil.values("kurtosis", kurtosis, "cps", c.combat().cps())) : pass();
    }
}

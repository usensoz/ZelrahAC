package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class MultiAuraA extends AbstractCheck {
    public MultiAuraA() { super("MultiAura", "A", CheckCategory.COMBAT, "Multiple targets within one client tick"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame)) return pass();
        boolean invalid = c.combat().targetChanged() && c.combat().attackIntervalMillis() < 45.0;
        return invalid ? fail(1.2, 90, CheckUtil.values("intervalMs", c.combat().attackIntervalMillis(),
                "targets", 2)) : pass();
    }
}

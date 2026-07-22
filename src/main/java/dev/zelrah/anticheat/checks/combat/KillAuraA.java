package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class KillAuraA extends AbstractCheck {
    public KillAuraA() { super("KillAura", "A", CheckCategory.COMBAT, "Implausible target switching and aim agreement"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.session().recentlyJoined(1500)) return pass();
        CombatGeometry.Sample sample = c.combatGeometry(frame);
        return c.combat().targetChanged() && c.combat().attackIntervalMillis() < 90.0
                && sample != null && sample.aimError() > 35.0
                ? fail(0.8, 70, CheckUtil.values("switchMs", c.combat().attackIntervalMillis(),
                "aimError", sample.aimError())) : pass();
    }
}

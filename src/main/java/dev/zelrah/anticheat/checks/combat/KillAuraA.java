package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class KillAuraA extends AbstractCheck {
    private int lastTarget = -1;
    private long lastSwitch;
    public KillAuraA() { super("KillAura", "A", CheckCategory.COMBAT, "Implausible target switching and aim agreement"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.combat(frame) || c.session().recentlyJoined(1500)) return pass();
        int target = frame.action().entityId();
        CombatGeometry.Sample sample = CombatGeometry.sample(c, target, frame.nanoTime());
        boolean switched = lastTarget != -1 && lastTarget != target;
        long interval = frame.nanoTime() - lastSwitch;
        if (switched) lastSwitch = frame.nanoTime();
        lastTarget = target;
        return switched && interval < 90_000_000L && sample != null && sample.aimError() > 35.0
                ? fail(0.8, 70, CheckUtil.values("switchMs", interval / 1_000_000.0, "aimError", sample.aimError())) : pass();
    }
}

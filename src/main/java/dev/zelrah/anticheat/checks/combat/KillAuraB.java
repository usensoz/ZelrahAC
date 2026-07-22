package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class KillAuraB extends AbstractCheck {
    private int previousTarget = -1;
    private boolean previousAimAccepted;

    public KillAuraB() {
        super("KillAura", "B", CheckCategory.COMBAT,
                "Rotation-deficient player target switching");
    }

    @Override
    protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
        if (!CheckUtil.combat(frame)) return pass();
        int target = frame.action().entityId();
        CombatGeometry.Sample sample = context.combatGeometry(frame);
        boolean stable = CheckUtil.stableCombatNetwork(context, 80.0, 0.08)
                && context.combat().movementSilenceMillis() < 200.0;
        boolean switched = previousTarget != -1 && previousTarget != target;
        double separation = switched
                ? CombatGeometry.angularSeparation(context, previousTarget, target, frame.nanoTime())
                : Double.NaN;
        double requiredTravel = Double.isFinite(separation) ? Math.max(4.0, separation * 0.45) : Double.POSITIVE_INFINITY;
        boolean rotationDeficit = context.combat().rotationTravelSinceAttack() + 3.0 < requiredTravel;
        boolean offRay = sample != null && sample.missed()
                && sample.aimError() > Math.max(10.0, separation * 0.22);
        boolean suspicious = stable && switched && previousAimAccepted && sample != null
                && context.combat().attackIntervalMillis() > 0.0
                && context.combat().attackIntervalMillis() < 220.0
                && separation > 28.0 && rotationDeficit && offRay;

        previousTarget = target;
        previousAimAccepted = sample != null && (!sample.missed() || sample.aimError() < 7.0);
        if (!suspicious) return pass();
        return fail(0.85, 76, CheckUtil.values("separation", separation,
                "rotationTravel", context.combat().rotationTravelSinceAttack())
                + " switchMs=" + String.format(java.util.Locale.ROOT, "%.2f",
                context.combat().attackIntervalMillis()));
    }
}

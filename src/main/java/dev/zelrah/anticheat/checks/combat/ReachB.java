package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class ReachB extends AbstractCheck {
    private static final int WINDOW = 24;
    private final double[] distances = new double[WINDOW];
    private int cursor;
    private int samples;

    public ReachB() {
        super("Reach", "B", CheckCategory.COMBAT,
                "Repeated low-excess historical reach");
    }

    @Override
    protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
        if (!CheckUtil.combat(frame) || !CheckUtil.stableCombatNetwork(context, 55.0, 0.05)
                || context.session().recentlyTeleported(1_500)) return pass();
        CombatGeometry.Sample sample = context.combatGeometry(frame);
        if (sample == null || sample.missed() || sample.historyDeltaMillis() > 120.0) return pass();
        distances[cursor] = sample.distance();
        cursor = (cursor + 1) % distances.length;
        if (samples < distances.length) samples++;
        if (samples < distances.length) return pass();

        double allowed = 3.02 + Math.min(0.08, context.latency().jitterMillis() * 0.0015);
        int excessive = 0;
        double excessTotal = 0.0;
        for (double distance : distances) {
            if (distance <= allowed) continue;
            excessive++;
            excessTotal += distance - allowed;
        }
        double meanExcess = excessive == 0 ? 0.0 : excessTotal / excessive;
        return excessive >= 20 && meanExcess > 0.035
                ? fail(0.45, 66, CheckUtil.values("excessHits", excessive,
                "meanExcess", meanExcess)) : pass();
    }
}

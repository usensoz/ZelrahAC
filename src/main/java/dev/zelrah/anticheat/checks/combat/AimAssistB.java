package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class AimAssistB extends AbstractCheck {
    private static final int WINDOW = 32;
    private final double[] aimErrors = new double[WINDOW];
    private int cursor;
    private int samples;

    public AimAssistB() {
        super("AimAssist", "B", CheckCategory.COMBAT,
                "Long-window target-center locking consistency");
    }

    @Override
    protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
        if (!CheckUtil.combat(frame) || context.rotation().cinematic()
                || !CheckUtil.stableCombatNetwork(context, 65.0, 0.06)) return pass();
        CombatGeometry.Sample sample = context.combatGeometry(frame);
        if (sample == null || sample.missed() || sample.directDistance() < 1.8
                || context.combat().rotationPacketsSinceAttack() == 0
                || context.combat().rotationTravelSinceAttack() < 0.20
                || context.combat().rotationTravelSinceAttack() > 55.0
                || context.movement().horizontal() < 0.055) return pass();
        aimErrors[cursor] = sample.aimError();
        cursor = (cursor + 1) % aimErrors.length;
        if (samples < aimErrors.length) samples++;
        if (samples < 28) return pass();

        double sum = 0.0;
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < samples; i++) {
            double value = aimErrors[i];
            sum += value;
            minimum = Math.min(minimum, value);
            maximum = Math.max(maximum, value);
        }
        double mean = sum / samples;
        double squared = 0.0;
        for (int i = 0; i < samples; i++) {
            double delta = aimErrors[i] - mean;
            squared += delta * delta;
        }
        double deviation = Math.sqrt(squared / (samples - 1));
        boolean locked = mean < 0.90 && deviation < 0.22 && maximum - minimum < 0.80;
        return locked ? fail(0.34, 59, CheckUtil.values("meanError", mean,
                "errorStdDev", deviation)) : pass();
    }
}

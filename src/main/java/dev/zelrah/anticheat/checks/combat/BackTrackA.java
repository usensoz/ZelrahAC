package dev.zelrah.anticheat.checks.combat;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class BackTrackA extends AbstractCheck {
    private int consecutive;

    public BackTrackA() {
        super("BackTrack", "A", CheckCategory.COMBAT,
                "Attacks during a client movement-packet suspension");
    }

    @Override
    protected CheckResult evaluate(PacketFrame frame, CheckContext context) {
        if (frame.isMovement()) {
            consecutive = 0;
            return pass();
        }
        if (!CheckUtil.combat(frame)) return pass();
        long transaction = context.latency().lastTransactionNanos();
        double transactionAge = transaction == 0 ? Double.POSITIVE_INFINITY
                : (frame.nanoTime() - transaction) / 1_000_000.0;
        boolean reliable = CheckUtil.stableCombatNetwork(context, 40.0, 0.025)
                && context.latency().pingMillis() <= 180.0
                && transactionAge >= 0.0 && transactionAge < 1_500.0;
        boolean suspended = context.combat().movementPacketsSinceAttack() == 0
                && context.combat().movementSilenceMillis() > 325.0
                && context.combat().movementSilenceMillis() < 2_000.0
                && context.combat().attackIntervalMillis() >= 40.0
                && context.combat().attackIntervalMillis() < 220.0
                && context.combat().cps() >= 3.0;
        if (!reliable || !suspended) {
            consecutive = Math.max(0, consecutive - 1);
            return pass();
        }
        if (++consecutive < 2) return pass();
        return fail(0.80, 78, CheckUtil.values("movementSilenceMs",
                context.combat().movementSilenceMillis(), "transactionAgeMs", transactionAge));
    }
}

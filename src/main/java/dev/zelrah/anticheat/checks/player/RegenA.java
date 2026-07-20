package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class RegenA extends AbstractCheck {
    private double health = -1;
    private long lastGain;
    private int fastGains;
    public RegenA() { super("Regen", "A", CheckCategory.PLAYER, "Health gains exceed legitimate server update cadence"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.SERVER_HEALTH) return pass();
        double next = frame.scalar();
        if (health >= 0 && next > health) {
            long interval = frame.nanoTime() - lastGain;
            fastGains = interval > 0 && interval < 180_000_000L ? fastGains + 1 : 0;
            lastGain = frame.nanoTime();
        }
        health = next;
        return fastGains >= 4 && c.environment().regenerationAmplifier() == 0
                ? fail(0.7, 70, CheckUtil.values("health", next, "fastGains", fastGains)) : pass();
    }
}

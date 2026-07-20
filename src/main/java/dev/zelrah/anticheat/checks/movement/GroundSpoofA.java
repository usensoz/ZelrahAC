package dev.zelrah.anticheat.checks.movement;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;

public final class GroundSpoofA extends AbstractCheck {
    private int mismatchTicks;
    private long lastMismatchNanos;

    public GroundSpoofA() { super("GroundSpoof", "A", CheckCategory.MOVEMENT, "Repeated false client-ground state"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (!CheckUtil.movementReady(frame, c) || !frame.movement().positionChanged()
                || !c.session().collision().fresh(System.nanoTime(), 175)
                || c.environment().unstableMovement()) {
            reset();
            return pass();
        }
        boolean mismatch = c.movement().clientGround() && !c.environment().groundNear();
        if (!mismatch) {
            mismatchTicks = Math.max(0, mismatchTicks - 2);
            lastMismatchNanos = 0;
            return pass();
        }
        if (lastMismatchNanos == 0 || frame.nanoTime() - lastMismatchNanos > 150_000_000L) mismatchTicks = 1;
        else mismatchTicks++;
        lastMismatchNanos = frame.nanoTime();
        if (mismatchTicks < 8 || (mismatchTicks & 3) != 0) return pass();
        return fail(0.75, Math.min(86, 58 + mismatchTicks),
                CheckUtil.values("vertical", c.movement().vertical(), "mismatchTicks", mismatchTicks));
    }

    private void reset() {
        mismatchTicks = 0;
        lastMismatchNanos = 0;
    }
}

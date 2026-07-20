package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.packet.PacketFrame;

public abstract class AbstractCheck implements Check {
    private static final long MINIMUM_VIOLATION_INTERVAL_NANOS = 1_000_000_000L;
    private final CheckInfo info;
    private CheckSettings settings = CheckSettings.DEFAULT;
    private double buffer;
    private double violationLevel;
    private long lastViolationNanos;

    protected AbstractCheck(String name, String type, CheckCategory category, String description) {
        this.info = new CheckInfo(name, type, category, description);
    }

    @Override
    public final void handle(PacketFrame frame, CheckContext context) {
        if (!settings.enabled()) return;
        if (context.session().services().exemptions().isExempt(context.session(), this)) return;
        if (frame.isMovement()) buffer = Math.max(0.0, buffer - settings.decay());
        CheckResult result = evaluate(frame, context);
        if (!result.suspicious()) return;
        buffer = Math.min(settings.maximumBuffer(), buffer + result.weight());
        if (buffer < settings.threshold()) return;
        if (lastViolationNanos != 0 && frame.nanoTime() - lastViolationNanos < MINIMUM_VIOLATION_INTERVAL_NANOS) return;
        lastViolationNanos = frame.nanoTime();
        violationLevel += Math.max(0.25, result.weight());
        context.session().services().violations().publish(context.session(), this, result, buffer, violationLevel);
        buffer = Math.max(0.0, buffer - Math.max(0.5, settings.threshold() * 0.25));
    }

    protected abstract CheckResult evaluate(PacketFrame frame, CheckContext context);

    protected final CheckResult fail(double weight, int confidence, String evidence) {
        return CheckResult.fail(weight, confidence, evidence);
    }

    protected final CheckResult pass() {
        return CheckResult.PASS;
    }

    @Override public CheckInfo info() { return info; }
    @Override public CheckSettings settings() { return settings; }
    @Override public void settings(CheckSettings settings) { this.settings = settings.validated(); }
    @Override public double buffer() { return buffer; }
    @Override public double violationLevel() { return violationLevel; }
}

package dev.zelrah.anticheat.check;

public record CheckResult(boolean suspicious, double weight, int confidence, String evidence) {
    public static final CheckResult PASS = new CheckResult(false, 0.0, 0, "");

    public static CheckResult fail(double weight, int confidence, String evidence) {
        return new CheckResult(true, Math.max(0.01, weight), Math.max(0, Math.min(100, confidence)), evidence);
    }
}

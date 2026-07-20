package dev.zelrah.anticheat.check;

public record CheckSettings(boolean enabled, boolean punishable, boolean setback, double threshold,
                            double maximumBuffer, double decay, double minimumTps, int maximumPing) {
    public static final CheckSettings DEFAULT = new CheckSettings(true, false, false, 8.0, 12.0, 0.08, 18.5, 350);

    public CheckSettings validated() {
        return new CheckSettings(enabled, punishable, setback,
                bounded(threshold, 1.0, 100.0, DEFAULT.threshold),
                bounded(maximumBuffer, 1.0, 100.0, DEFAULT.maximumBuffer),
                bounded(decay, 0.0, 10.0, DEFAULT.decay),
                bounded(minimumTps, 1.0, 20.0, DEFAULT.minimumTps),
                maximumPing >= 50 && maximumPing <= 5000 ? maximumPing : DEFAULT.maximumPing);
    }

    private static double bounded(double value, double min, double max, double fallback) {
        return Double.isFinite(value) && value >= min && value <= max ? value : fallback;
    }
}

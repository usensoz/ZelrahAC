package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.check.CheckCategory;
import dev.zelrah.anticheat.util.MathUtil;

import java.util.EnumMap;
import java.util.Map;

public final class RiskProfile {
    private final Map<CheckCategory, Double> categories = new EnumMap<>(CheckCategory.class);
    private double risk;
    private long lastUpdate = System.nanoTime();

    public synchronized double record(CheckCategory category, int confidence, double weight, double correlationBonus) {
        decay();
        double contribution = confidence / 100.0 * weight * 4.0 + correlationBonus;
        categories.merge(category, contribution, (oldValue, value) -> Math.min(100.0, oldValue + value));
        risk = MathUtil.clamp(risk + contribution, 0.0, 100.0);
        return risk;
    }

    public synchronized double current() {
        decay();
        return risk;
    }

    public synchronized Map<CheckCategory, Double> categories() {
        decay();
        return Map.copyOf(categories);
    }

    private void decay() {
        long now = System.nanoTime();
        double seconds = (now - lastUpdate) / 1_000_000_000.0;
        if (seconds <= 0) return;
        risk = Math.max(0.0, risk - seconds * 0.04);
        categories.replaceAll((key, value) -> Math.max(0.0, value - seconds * 0.02));
        lastUpdate = now;
    }
}

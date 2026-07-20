package dev.zelrah.anticheat.config;

import dev.zelrah.anticheat.check.CheckSettings;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CheckSettingsRepository {
    private final Map<String, CheckSettings> settings = new ConcurrentHashMap<>();

    public CheckSettings get(String key) {
        return settings.getOrDefault(key.toLowerCase(), CheckSettings.DEFAULT);
    }

    public void put(String key, CheckSettings value) {
        settings.put(key.toLowerCase(), value.validated());
    }

    public boolean setEnabled(String key, boolean enabled) {
        String normalized = key.toLowerCase();
        CheckSettings current = settings.get(normalized);
        if (current == null) return false;
        put(normalized, new CheckSettings(enabled, current.punishable(), current.setback(), current.threshold(),
                current.maximumBuffer(), current.decay(), current.minimumTps(), current.maximumPing()));
        return true;
    }

    public Map<String, CheckSettings> snapshot() {
        return Map.copyOf(settings);
    }
}

package dev.zelrah.anticheat.integration.combatlogx;

public record CombatTagStatus(boolean available, boolean tagged, long taggedMillis, String pluginVersion) {
    public static CombatTagStatus unavailable() {
        return new CombatTagStatus(false, false, 0L, "not-installed");
    }
}

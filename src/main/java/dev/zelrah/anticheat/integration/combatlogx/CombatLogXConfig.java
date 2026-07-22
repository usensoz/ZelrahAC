package dev.zelrah.anticheat.integration.combatlogx;

public record CombatLogXConfig(boolean enabled, boolean untagAdministrativeRemovals,
                               boolean showStatusInProfiles, boolean auditPunishments) {
    public static final CombatLogXConfig DEFAULT = new CombatLogXConfig(true, true, true, true);
}

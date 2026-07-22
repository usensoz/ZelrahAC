package dev.zelrah.anticheat.punishment;

import dev.zelrah.anticheat.check.Violation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import dev.zelrah.anticheat.check.CheckCategory;

public final class PunishmentManager {
    private final PunishmentExecutor executor;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();
    private volatile PunishmentMode mode = PunishmentMode.SHADOW;
    private volatile Map<CheckCategory, PunishmentPlan> plans = Map.of();

    public PunishmentManager(PunishmentExecutor executor) {
        this.executor = executor;
    }

    public void handle(Violation violation, boolean punishable, boolean setback) {
        if (mode != PunishmentMode.ACTIVE || !punishable) return;
        String key = violation.playerId() + ":" + violation.check().key();
        long now = System.nanoTime();
        Long previous = cooldowns.put(key, now);
        if (previous != null && now - previous < 2_000_000_000L) return;
        PunishmentPlan plan = plans.get(violation.check().category());
        if (plan == null) return;
        if (violation.risk() >= plan.commandRisk()) executor.command(
                plan.command().replace("%player%", violation.playerName()), "ZelrahAC:AntiCheat");
        else if (violation.risk() >= plan.kickRisk()) executor.kick(violation.playerId(), plan.kickMessage());
        else if (setback && violation.confidence() >= plan.setbackConfidence()) executor.setback(violation.playerId());
    }

    public boolean force(UUID playerId, String playerName) {
        return force(playerId, playerName, "CONSOLE");
    }

    public boolean force(UUID playerId, String playerName, String actor) {
        if (mode != PunishmentMode.ACTIVE) return false;
        PunishmentPlan plan = plans.get(CheckCategory.COMBAT);
        if (plan == null) return false;
        executor.command(plan.command().replace("%player%", playerName), actor);
        return true;
    }

    public PunishmentMode mode() { return mode; }
    public void mode(PunishmentMode mode) { this.mode = mode; }
    public void configure(Map<CheckCategory, PunishmentPlan> plans) {
        this.plans = Map.copyOf(plans);
    }
}

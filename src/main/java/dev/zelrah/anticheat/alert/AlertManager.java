package dev.zelrah.anticheat.alert;

import dev.zelrah.anticheat.check.Violation;

import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class AlertManager {
    private final Set<UUID> alerts = ConcurrentHashMap.newKeySet();
    private final Set<UUID> verbose = ConcurrentHashMap.newKeySet();
    private final Map<UUID, UUID> inspecting = new ConcurrentHashMap<>();
    private final BiConsumer<UUID, String> messenger;

    public AlertManager(BiConsumer<UUID, String> messenger) {
        this.messenger = messenger;
    }

    public boolean toggleAlerts(UUID playerId) { return toggle(alerts, playerId); }
    public boolean toggleVerbose(UUID playerId) { return toggle(verbose, playerId); }
    public boolean toggleInspect(UUID viewerId, UUID targetId) {
        UUID current = inspecting.get(viewerId);
        if (targetId.equals(current)) { inspecting.remove(viewerId); return false; }
        inspecting.put(viewerId, targetId);
        return true;
    }

    public void publish(Violation violation) {
        String compact = "<dark_gray>[<gold>ZelrahAC</gold>]</dark_gray> <yellow>" + violation.playerName()
                + "</yellow> <gray>failed</gray> <white>" + violation.check().name() + " " + violation.check().type()
                + "</white> <gray>VL</gray> <red>" + String.format(java.util.Locale.ROOT, "%.1f", violation.violationLevel())
                + "</red> <gray>confidence</gray> <aqua>" + violation.confidence() + "%</aqua>";
        for (UUID viewer : alerts) messenger.accept(viewer, compact);
        String detail = compact + " <dark_gray>" + violation.evidence() + " risk="
                + String.format(java.util.Locale.ROOT, "%.1f", violation.risk()) + "</dark_gray>";
        for (UUID viewer : verbose) messenger.accept(viewer, detail);
        for (Map.Entry<UUID, UUID> inspection : inspecting.entrySet()) {
            if (inspection.getValue().equals(violation.playerId())) messenger.accept(inspection.getKey(), detail);
        }
    }

    private static boolean toggle(Set<UUID> set, UUID playerId) {
        if (set.remove(playerId)) return false;
        set.add(playerId);
        return true;
    }
}

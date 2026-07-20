package dev.zelrah.anticheat.evidence;

import dev.zelrah.anticheat.check.Violation;
import dev.zelrah.anticheat.data.PlayerSession;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EvidenceService {
    private final Map<UUID, EvidenceSnapshot> latest = new ConcurrentHashMap<>();

    public EvidenceSnapshot capture(PlayerSession session, Violation violation) {
        long cutoff = System.nanoTime() - 30_000_000_000L;
        EvidenceSnapshot snapshot = new EvidenceSnapshot(violation,
                session.history().snapshot(frame -> frame.nanoTime() >= cutoff),
                session.gameplay().current(System.nanoTime()), session.latency().current(),
                session.firewall().snapshot(System.nanoTime()));
        latest.put(session.playerId(), snapshot);
        return snapshot;
    }

    public EvidenceSnapshot latest(UUID playerId) {
        return latest.get(playerId);
    }

    public List<EvidenceSnapshot> all() {
        return List.copyOf(latest.values());
    }
}

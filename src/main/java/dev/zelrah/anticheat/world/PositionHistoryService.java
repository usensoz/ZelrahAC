package dev.zelrah.anticheat.world;

import dev.zelrah.anticheat.packet.Vec3;
import dev.zelrah.anticheat.util.RingBuffer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PositionHistoryService {
    private final Map<Integer, RingBuffer<PositionSample>> histories = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> entityIds = new ConcurrentHashMap<>();

    public void bind(UUID playerId, int entityId) {
        entityIds.put(playerId, entityId);
        histories.computeIfAbsent(entityId, ignored -> new RingBuffer<>(160));
    }

    public void record(int entityId, long nanoTime, Vec3 position) {
        histories.computeIfAbsent(entityId, ignored -> new RingBuffer<>(160)).add(new PositionSample(nanoTime, position));
    }

    public PositionSample at(int entityId, long targetNanos) {
        RingBuffer<PositionSample> history = histories.get(entityId);
        if (history == null) return null;
        return history.closest(PositionSample::nanoTime, targetNanos);
    }

    public void remove(UUID playerId) {
        Integer id = entityIds.remove(playerId);
        if (id != null) histories.remove(id);
    }

    public int trackedEntities() {
        return histories.size();
    }
}

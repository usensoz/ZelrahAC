package dev.zelrah.anticheat.packet;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class SequenceProvider {
    private final ConcurrentHashMap<UUID, AtomicLong> sequences = new ConcurrentHashMap<>();

    public long next(UUID playerId) {
        return sequences.computeIfAbsent(playerId, ignored -> new AtomicLong()).incrementAndGet();
    }

    public void remove(UUID playerId) {
        sequences.remove(playerId);
    }
}

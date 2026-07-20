package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.check.CheckFactory;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;

public final class PlayerSessionManager {
    private final ConcurrentMap<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final SessionServices services;
    private final CheckFactory checkFactory;

    public PlayerSessionManager(SessionServices services, CheckFactory checkFactory) {
        this.services = services;
        this.checkFactory = checkFactory;
    }

    public PlayerSession create(UUID playerId, String name, int entityId) {
        PlayerSession previous = sessions.remove(playerId);
        if (previous != null) services.positions().remove(playerId);
        PlayerSession session = new PlayerSession(playerId, name, entityId, services, checkFactory.createChecks());
        sessions.put(playerId, session);
        return session;
    }

    public PlayerSession get(UUID playerId) {
        return sessions.get(playerId);
    }

    public PlayerSession get(String playerName) {
        for (PlayerSession session : sessions.values()) {
            if (session.playerName().equalsIgnoreCase(playerName)) return session;
        }
        return null;
    }

    public void remove(UUID playerId) {
        sessions.remove(playerId);
        services.positions().remove(playerId);
    }

    public Collection<PlayerSession> all() {
        return List.copyOf(sessions.values());
    }

    public void forEach(Consumer<PlayerSession> consumer) {
        sessions.forEach((ignored, session) -> consumer.accept(session));
    }

    public void clear() {
        for (UUID playerId : sessions.keySet()) services.positions().remove(playerId);
        sessions.clear();
    }
}

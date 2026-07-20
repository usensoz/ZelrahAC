package dev.zelrah.anticheat.packet;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.data.PlayerSessionManager;

import java.util.UUID;

public final class PacketPipeline {
    private final PlayerSessionManager sessions;

    public PacketPipeline(PlayerSessionManager sessions) {
        this.sessions = sessions;
    }

    public boolean receive(UUID playerId, PacketFrame frame) {
        PlayerSession session = sessions.get(playerId);
        return session != null && session.process(frame);
    }

    public boolean send(UUID playerId, PacketFrame frame) {
        PlayerSession session = sessions.get(playerId);
        return session != null && session.process(frame);
    }
}

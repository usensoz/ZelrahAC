package dev.zelrah.anticheat.punishment;

import java.util.UUID;

public interface PunishmentExecutor {
    void setback(UUID playerId);
    void kick(UUID playerId, String message);
    void command(String command, String actor);
}

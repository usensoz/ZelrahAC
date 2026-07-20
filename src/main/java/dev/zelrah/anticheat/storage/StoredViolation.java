package dev.zelrah.anticheat.storage;

import java.time.Instant;
import java.util.UUID;

public record StoredViolation(UUID playerId, String playerName, String checkKey, double violationLevel,
                              int confidence, double risk, String evidence, Instant createdAt) {
}

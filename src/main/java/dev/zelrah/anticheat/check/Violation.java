package dev.zelrah.anticheat.check;

import java.time.Instant;
import java.util.UUID;

public record Violation(UUID playerId, String playerName, CheckInfo check, double violationLevel,
                        double buffer, int confidence, double risk, String evidence, Instant time) {
}

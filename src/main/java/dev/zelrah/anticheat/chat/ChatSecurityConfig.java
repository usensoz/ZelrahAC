package dev.zelrah.anticheat.chat;

import java.util.List;

public record ChatSecurityConfig(boolean enabled, boolean cancelSuspiciousMessages,
                                 Flood flood, Spam spam, Profanity profanity, Actions actions) {
    public ChatSecurityConfig {
        if (flood == null || spam == null || profanity == null || actions == null) {
            throw new IllegalArgumentException("Chat security sections cannot be null");
        }
    }

    public record Flood(long minimumIntervalMillis, int rapidBurstAllowance,
                        long windowMillis, int maximumMessages,
                        double bufferThreshold, double increment, double decayPerSecond,
                        int minimumIncidents) { }

    public record Spam(long duplicateWindowMillis, double similarityThreshold,
                       int repeatedCharacterLimit, double bufferThreshold, double increment,
                       double decayPerSecond, int minimumIncidents) { }

    public record Profanity(boolean enabled, List<String> words, double bufferThreshold,
                            double increment, double decayPerSecond, int minimumIncidents) {
        public Profanity {
            words = words == null ? List.of() : List.copyOf(words);
        }
    }

    public record Actions(boolean automaticMute, long automaticMuteSeconds,
                          long warningCooldownMillis, long incidentResetMillis,
                          boolean staffAlerts, String muteReason) {
        public Actions {
            if (muteReason == null || muteReason.isBlank()) {
                muteReason = "Tekrarlanan sohbet ihlali: %type%";
            }
        }
    }
}

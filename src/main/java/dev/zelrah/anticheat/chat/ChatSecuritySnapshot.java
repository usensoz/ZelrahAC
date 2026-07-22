package dev.zelrah.anticheat.chat;

public record ChatSecuritySnapshot(double floodBuffer, int floodIncidents,
                                   double spamBuffer, int spamIncidents,
                                   double profanityBuffer, int profanityIncidents,
                                   long blockedMessages) {
    public static final ChatSecuritySnapshot EMPTY = new ChatSecuritySnapshot(0.0, 0,
            0.0, 0, 0.0, 0, 0);
}

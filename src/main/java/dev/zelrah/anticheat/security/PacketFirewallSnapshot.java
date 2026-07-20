package dev.zelrah.anticheat.security;

public record PacketFirewallSnapshot(long acceptedPackets, long rateLimitedPackets, long invalidPackets,
                                     long oversizedPackets, FirewallReason lastReason, boolean throttled) {
    public static final PacketFirewallSnapshot ZERO = new PacketFirewallSnapshot(0, 0, 0, 0,
            FirewallReason.NONE, false);
}

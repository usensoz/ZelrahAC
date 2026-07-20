package dev.zelrah.anticheat.security;

import java.util.concurrent.atomic.LongAdder;

public final class PacketFirewallService {
    private final LongAdder accepted = new LongAdder();
    private final LongAdder rateLimited = new LongAdder();
    private final LongAdder invalid = new LongAdder();
    private final LongAdder oversized = new LongAdder();
    private volatile PacketFirewallConfig config = PacketFirewallConfig.DEFAULT;

    public void configure(PacketFirewallConfig config) {
        this.config = config == null ? PacketFirewallConfig.DEFAULT : config;
    }

    public PacketFirewall createFirewall() {
        return new PacketFirewall(this);
    }

    PacketFirewallConfig config() {
        return config;
    }

    void accepted() { accepted.increment(); }
    void rateLimited() { rateLimited.increment(); }
    void invalid() { invalid.increment(); }
    void oversized() { oversized.increment(); }

    public PacketFirewallSnapshot totals() {
        return new PacketFirewallSnapshot(accepted.sum(), rateLimited.sum(), invalid.sum(), oversized.sum(),
                FirewallReason.NONE, false);
    }
}

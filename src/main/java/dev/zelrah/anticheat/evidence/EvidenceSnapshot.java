package dev.zelrah.anticheat.evidence;

import dev.zelrah.anticheat.check.Violation;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.processor.GameplaySnapshot;
import dev.zelrah.anticheat.processor.LatencySnapshot;
import dev.zelrah.anticheat.security.PacketFirewallSnapshot;

import java.util.List;

public record EvidenceSnapshot(Violation violation, List<PacketFrame> packets, GameplaySnapshot gameplay,
                               LatencySnapshot latency, PacketFirewallSnapshot firewall) {
    public EvidenceSnapshot(Violation violation, List<PacketFrame> packets) {
        this(violation, packets, GameplaySnapshot.ZERO, LatencySnapshot.DEFAULT, PacketFirewallSnapshot.ZERO);
    }
}

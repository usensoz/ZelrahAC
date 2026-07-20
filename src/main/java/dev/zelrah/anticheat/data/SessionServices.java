package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.check.ViolationService;
import dev.zelrah.anticheat.evidence.EvidenceService;
import dev.zelrah.anticheat.exemption.ExemptionManager;
import dev.zelrah.anticheat.metrics.CheckProfiler;
import dev.zelrah.anticheat.world.PositionHistoryService;
import dev.zelrah.anticheat.security.PacketFirewallService;

public record SessionServices(ExemptionManager exemptions, ViolationService violations,
                              EvidenceService evidence, CheckProfiler profiler,
                              PositionHistoryService positions, PacketFirewallService firewall) {
}

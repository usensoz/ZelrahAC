package dev.zelrah.anticheat;

import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.check.ViolationService;
import dev.zelrah.anticheat.data.*;
import dev.zelrah.anticheat.evidence.EvidenceService;
import dev.zelrah.anticheat.exemption.*;
import dev.zelrah.anticheat.metrics.CheckProfiler;
import dev.zelrah.anticheat.processor.EnvironmentState;
import dev.zelrah.anticheat.world.PositionHistoryService;
import dev.zelrah.anticheat.security.PacketFirewallService;

import java.util.List;
import java.util.UUID;

public final class TestFixtures {
    private TestFixtures() { }

    public static EnvironmentState environment() {
        return new EnvironmentState(true, true, false, false, false, false, false, false, false, false,
                false, false, false, false, false, false, false, 0, 0, 0, 0.1);
    }

    public static EnvironmentState environment(boolean ice, boolean slime, boolean elytra, int speed) {
        return new EnvironmentState(true, true, false, false, false, false, false, ice, slime, false,
                false, false, elytra, false, false, false, false, speed, 0, 0, 0.1);
    }

    public static Bundle session(List<Check> checks) {
        ExemptionManager exemptions = new ExemptionManager();
        exemptions.configure(new ExemptionPolicy(0, 0, 0, 1.0, false));
        ViolationService violations = new ViolationService();
        PositionHistoryService positions = new PositionHistoryService();
        SessionServices services = new SessionServices(exemptions, violations, new EvidenceService(),
                new CheckProfiler(), positions, new PacketFirewallService());
        PlayerSession session = new PlayerSession(UUID.randomUUID(), "Tester", 1, services, checks);
        session.collision().update(environment());
        session.movement().teleport(dev.zelrah.anticheat.packet.Vec3.ZERO);
        return new Bundle(session, violations, exemptions, positions);
    }

    public record Bundle(PlayerSession session, ViolationService violations, ExemptionManager exemptions,
                         PositionHistoryService positions) { }
}

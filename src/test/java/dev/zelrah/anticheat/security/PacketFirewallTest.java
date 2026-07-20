package dev.zelrah.anticheat.security;

import dev.zelrah.anticheat.packet.MovementData;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.packet.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PacketFirewallTest {
    @Test
    void tokenBucketsAllowNormalTrafficAndStopFloods() {
        PacketFirewallService service = new PacketFirewallService();
        PacketFirewallConfig defaults = PacketFirewallConfig.DEFAULT;
        service.configure(new PacketFirewallConfig(true, 100, 40, defaults.combatPacketsPerSecond(),
                defaults.interactionPacketsPerSecond(), defaults.inventoryPacketsPerSecond(),
                defaults.payloadPacketsPerSecond(), defaults.chatPacketsPerSecond(), defaults.otherPacketsPerSecond(),
                1.0, defaults.maximumPluginMessageBytes(), defaults.maximumBookCharacters(),
                defaults.maximumSignCharacters(), defaults.maximumCommandCharacters(), defaults.maximumCoordinate()));
        PacketFirewall firewall = service.createFirewall();
        long now = 1_000_000_000L;
        for (int i = 0; i < 40; i++) assertEquals(PacketFirewall.Decision.ALLOW,
                firewall.inspect(PacketCategory.MOVEMENT, now));
        assertEquals(PacketFirewall.Decision.DROP, firewall.inspect(PacketCategory.MOVEMENT, now));
        assertEquals(PacketFirewall.Decision.ALLOW, firewall.inspect(PacketCategory.MOVEMENT, now + 1_000_000_000L));
        assertEquals(1, firewall.snapshot(now).rateLimitedPackets());
    }

    @Test
    void rejectsOnlyStructurallyInvalidMovement() {
        PacketFirewall firewall = new PacketFirewallService().createFirewall();
        PacketFrame valid = PacketFrame.movement(1, 1, PacketKind.MOVE_ROTATION,
                new MovementData(new Vec3(10, 64, -10), 20, 10, true, true, true));
        PacketFrame invalid = PacketFrame.movement(2, 2, PacketKind.MOVE,
                new MovementData(new Vec3(Double.NaN, 64, 0), 0, 0, true, false, true));
        assertEquals(PacketFirewall.Decision.ALLOW, firewall.validate(valid));
        assertEquals(PacketFirewall.Decision.DROP, firewall.validate(invalid));
        assertEquals(FirewallReason.INVALID_POSITION, firewall.snapshot(2).lastReason());
    }

    @Test
    void oversizedPayloadIsBoundedWithoutAQueue() {
        PacketFirewall firewall = new PacketFirewallService().createFirewall();
        assertEquals(PacketFirewall.Decision.DROP,
                firewall.inspectPayload(PayloadType.PLUGIN_MESSAGE, 40_000, 0, 10));
        PacketFirewallSnapshot snapshot = firewall.snapshot(10);
        assertTrue(snapshot.throttled());
        assertEquals(1, snapshot.oversizedPackets());
    }
}

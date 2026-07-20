package dev.zelrah.anticheat.benchmark;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.check.DefaultCheckFactory;
import dev.zelrah.anticheat.config.CheckSettingsRepository;
import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.packet.*;
import dev.zelrah.anticheat.security.PacketCategory;
import dev.zelrah.anticheat.security.PacketFirewall;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTimeout;

class PacketPipelineBenchmarkTest {
    @Test
    void processesSyntheticLoadForTwoHundredPlayers() {
        assertTimeout(Duration.ofSeconds(12), () -> {
            List<PlayerSession> players = new ArrayList<>(200);
            DefaultCheckFactory factory = new DefaultCheckFactory(new CheckSettingsRepository());
            for (int i = 0; i < 200; i++) players.add(TestFixtures.session(factory.createChecks()).session());
            for (int tick = 1; tick <= 100; tick++) {
                long time = tick * 50_000_000L;
                for (int player = 0; player < players.size(); player++) {
                    double x = tick * 0.12;
                    PlayerSession session = players.get(player);
                    if (session.firewall().inspect(PacketCategory.MOVEMENT, time) == PacketFirewall.Decision.ALLOW) {
                        session.process(PacketFrame.movement(tick, time, PacketKind.MOVE_ROTATION,
                                new MovementData(new Vec3(x, 64, player), tick, 0, true, true, true)));
                    }
                }
            }
        });
    }
}

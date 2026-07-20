package dev.zelrah.anticheat.replay;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.evidence.EvidenceSnapshot;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReplayServiceTest {
    @Test
    void replaysRecordedPacketStreamInTemporalOrder() {
        PacketFrame first = PacketFrame.action(1, 1_000_000_000L, PacketKind.SWING, ActionData.NONE);
        PacketFrame second = PacketFrame.action(2, 1_050_000_000L, PacketKind.ATTACK,
                new ActionData(2, 0, 0, 0, -1, false, 0));
        Violation violation = new Violation(UUID.randomUUID(), "Tester",
                new CheckInfo("Test", "A", CheckCategory.COMBAT, "test"), 1, 1, 80, 20, "evidence", Instant.now());
        ReplaySession replay = new ReplayService().create(new EvidenceSnapshot(violation, List.of(first, second)));
        assertEquals(1, replay.advance(1).size());
        List<ReplayFrame> later = replay.advance(50_000_000L);
        assertEquals(1, later.size());
        assertEquals(PacketKind.ATTACK, later.getFirst().packet().kind());
        assertTrue(replay.finished());
    }
}

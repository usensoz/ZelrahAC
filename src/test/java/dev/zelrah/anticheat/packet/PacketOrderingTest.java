package dev.zelrah.anticheat.packet;

import dev.zelrah.anticheat.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PacketOrderingTest {
    @Test
    void rejectsDuplicateAndOutOfOrderFrames() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        assertTrue(bundle.session().process(PacketFrame.action(2, 2, PacketKind.SWING, ActionData.NONE)));
        assertFalse(bundle.session().process(PacketFrame.action(1, 1, PacketKind.SWING, ActionData.NONE)));
        assertFalse(bundle.session().process(PacketFrame.action(2, 3, PacketKind.SWING, ActionData.NONE)));
        assertEquals(1, bundle.session().history().size());
    }
}

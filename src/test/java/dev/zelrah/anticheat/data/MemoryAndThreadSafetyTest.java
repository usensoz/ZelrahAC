package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.TestFixtures;
import dev.zelrah.anticheat.check.CheckFactory;
import dev.zelrah.anticheat.packet.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class MemoryAndThreadSafetyTest {
    @Test
    void removingSessionReleasesPositionHistory() {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        PlayerSession original = bundle.session();
        CheckFactory factory = List::of;
        PlayerSessionManager manager = new PlayerSessionManager(original.services(), factory);
        UUID id = UUID.randomUUID();
        int before = bundle.positions().trackedEntities();
        manager.create(id, "Disposable", 44);
        assertEquals(before + 1, bundle.positions().trackedEntities());
        manager.create(id, "Disposable", 45);
        assertEquals(before + 1, bundle.positions().trackedEntities());
        manager.remove(id);
        assertNull(manager.get(id));
        assertEquals(before, bundle.positions().trackedEntities());
    }

    @Test
    void concurrentPacketDeliveryDoesNotCorruptHistory() throws Exception {
        TestFixtures.Bundle bundle = TestFixtures.session(List.of());
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int worker = 0; worker < 4; worker++) {
                int offset = worker * 250;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 1; i <= 250; i++) bundle.session().process(PacketFrame.action(offset + i,
                            System.nanoTime(), PacketKind.SWING, ActionData.NONE));
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) future.get(5, TimeUnit.SECONDS);
            assertTrue(bundle.session().history().size() > 0);
            assertTrue(bundle.session().history().size() <= 1000);
        } finally {
            pool.shutdownNow();
        }
    }
}

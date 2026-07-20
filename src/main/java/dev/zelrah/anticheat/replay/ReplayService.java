package dev.zelrah.anticheat.replay;

import dev.zelrah.anticheat.evidence.EvidenceSnapshot;
import dev.zelrah.anticheat.packet.PacketFrame;

import java.util.ArrayList;
import java.util.List;

public final class ReplayService {
    public ReplaySession create(EvidenceSnapshot snapshot) {
        if (snapshot == null || snapshot.packets().isEmpty()) return new ReplaySession(List.of());
        long start = snapshot.packets().getFirst().nanoTime();
        List<ReplayFrame> frames = new ArrayList<>(snapshot.packets().size());
        for (PacketFrame packet : snapshot.packets()) frames.add(new ReplayFrame(packet.nanoTime() - start, packet));
        return new ReplaySession(frames);
    }
}

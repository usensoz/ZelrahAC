package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class TowerA extends AbstractCheck {
    public TowerA() { super("Tower", "A", CheckCategory.PLAYER, "Rapid underfoot placement with invalid vertical cycle"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.BLOCK_PLACE) return pass();
        boolean underfoot = frame.action().blockY() <= Math.floor(c.movement().to().y()) - 1
                && Math.abs(frame.action().blockX() + 0.5 - c.movement().to().x()) < 0.9
                && Math.abs(frame.action().blockZ() + 0.5 - c.movement().to().z()) < 0.9;
        return underfoot && c.action().placeIntervalMillis() > 0 && c.action().placeIntervalMillis() < 90
                && c.movement().vertical() > 0.42 && c.movement().horizontal() < 0.08
                ? fail(0.6, 65, CheckUtil.values("vertical", c.movement().vertical(), "intervalMs", c.action().placeIntervalMillis())) : pass();
    }
}

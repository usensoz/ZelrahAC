package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.packet.Vec3;

public final class ScaffoldA extends AbstractCheck {
    public ScaffoldA() { super("Scaffold", "A", CheckCategory.PLAYER, "Combined placement timing, ray, face and movement anomaly"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.BLOCK_PLACE || c.session().recentlyTeleported(1000)) return pass();
        Vec3 eye = c.movement().to().add(new Vec3(0, 1.62, 0));
        Vec3 block = new Vec3(frame.action().blockX() + 0.5, frame.action().blockY() + 0.5, frame.action().blockZ() + 0.5);
        double aimError = CheckUtil.rotationDistanceTo(eye, block, c.rotation().yaw(), c.rotation().pitch());
        double reach = Math.sqrt(eye.distanceSquared(block));
        int score = 0;
        if (c.action().placeIntervalMillis() > 0 && c.action().placeIntervalMillis() < 65) score++;
        if (aimError > 55) score += 2;
        if (reach > 5.0) score += 2;
        if (frame.action().face() < 0 || frame.action().face() > 5) score += 2;
        if (c.movement().horizontal() > 0.22 && !c.action().sneaking()) score++;
        return score >= 4 ? fail(0.65, Math.min(92, 45 + score * 7),
                "score=" + score + " " + CheckUtil.values("aim", aimError, "reach", reach)) : pass();
    }
}

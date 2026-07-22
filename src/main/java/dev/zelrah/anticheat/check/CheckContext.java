package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.data.PlayerSession;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.processor.*;

public final class CheckContext {
    private final PlayerSession session;
    private long geometryNanos = Long.MIN_VALUE;
    private int geometryTarget = Integer.MIN_VALUE;
    private CombatGeometry.Sample geometrySample;

    public CheckContext(PlayerSession session) {
        this.session = session;
    }

    public PlayerSession session() { return session; }
    public MovementSnapshot movement() { return session.movement().current(); }
    public RotationSnapshot rotation() { return session.rotation().current(); }
    public CombatSnapshot combat() { return session.combat().current(); }
    public VelocitySnapshot velocity() { return session.velocity().current(); }
    public LatencySnapshot latency() { return session.latency().current(); }
    public EnvironmentState environment() { return session.collision().current(); }
    public ActionSnapshot action() { return session.action().current(); }

    public CombatGeometry.Sample combatGeometry(PacketFrame frame) {
        return combatGeometry(frame.action().entityId(), frame.nanoTime());
    }

    CombatGeometry.Sample combatGeometry(int targetId, long attackNanos) {
        if (geometryNanos != attackNanos || geometryTarget != targetId) {
            geometryNanos = attackNanos;
            geometryTarget = targetId;
            geometrySample = CombatGeometry.compute(this, targetId, attackNanos);
        }
        return geometrySample;
    }
}

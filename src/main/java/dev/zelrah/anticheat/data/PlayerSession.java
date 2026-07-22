package dev.zelrah.anticheat.data;

import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.check.CheckContext;
import dev.zelrah.anticheat.correlation.CorrelationEngine;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.processor.*;
import dev.zelrah.anticheat.util.RingBuffer;
import dev.zelrah.anticheat.security.PacketFirewall;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerSession {
    private final UUID playerId;
    private final String playerName;
    private final int entityId;
    private final SessionServices services;
    private final RingBuffer<PacketFrame> history = new RingBuffer<>(1600);
    private final MovementProcessor movement = new MovementProcessor();
    private final RotationProcessor rotation = new RotationProcessor();
    private final CombatProcessor combat = new CombatProcessor();
    private final VelocityProcessor velocity = new VelocityProcessor();
    private final CollisionProcessor collision = new CollisionProcessor();
    private final LatencyProcessor latency = new LatencyProcessor();
    private final ActionProcessor action = new ActionProcessor();
    private final GameplayProcessor gameplay = new GameplayProcessor();
    private final PacketFirewall firewall;
    private final RiskProfile risk = new RiskProfile();
    private final CorrelationEngine correlation = new CorrelationEngine();
    private final List<Check> checks;
    private final CheckContext context;
    private long lastSequence = -1;
    private int positionHeartbeat;
    private long joinedNanos = System.nanoTime();
    private long teleportNanos;
    private long worldChangeNanos;
    private volatile boolean bypass;
    private volatile boolean flightAllowed;
    private volatile boolean bedrock;
    private volatile boolean bedrockKnown;
    private final Set<String> checkBypasses = ConcurrentHashMap.newKeySet();

    public PlayerSession(UUID playerId, String playerName, int entityId, SessionServices services, List<Check> checks) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.entityId = entityId;
        this.services = services;
        this.firewall = services.firewall().createFirewall();
        this.checks = List.copyOf(checks);
        this.context = new CheckContext(this);
        services.positions().bind(playerId, entityId);
    }

    public synchronized boolean process(PacketFrame frame) {
        if (frame.sequence() <= lastSequence) return false;
        lastSequence = frame.sequence();
        history.add(frame);
        EnvironmentState environment = collision.current();
        movement.process(frame, environment);
        rotation.process(frame);
        combat.process(frame, rotation.current());
        action.process(frame);
        latency.process(frame);
        velocity.process(frame, movement.current());
        gameplay.process(frame, movement.current());
        if (frame.isMovement() && (frame.movement().positionChanged() || (++positionHeartbeat & 3) == 0)) {
            services.positions().record(entityId, frame.nanoTime(), movement.current().to());
        }
        if (frame.kind() == PacketKind.SERVER_TELEPORT) {
            teleportNanos = frame.nanoTime();
            movement.teleport(frame.velocity());
        }
        if (frame.kind() == PacketKind.WORLD_CHANGE) worldChangeNanos = frame.nanoTime();
        boolean profileSample = (frame.sequence() & 31L) == 0L;
        for (int i = 0; i < checks.size(); i++) {
            Check check = checks.get(i);
            if (profileSample) {
                long start = System.nanoTime();
                check.handle(frame, context);
                services.profiler().recordSample(check.info().key(), System.nanoTime() - start, 32);
            } else {
                check.handle(frame, context);
            }
        }
        return true;
    }

    public boolean recentlyJoined(long millis) { return System.nanoTime() - joinedNanos < millis * 1_000_000L; }
    public boolean recentlyTeleported(long millis) { return System.nanoTime() - teleportNanos < millis * 1_000_000L; }
    public boolean recentlyChangedWorld(long millis) { return System.nanoTime() - worldChangeNanos < millis * 1_000_000L; }
    public UUID playerId() { return playerId; }
    public String playerName() { return playerName; }
    public int entityId() { return entityId; }
    public SessionServices services() { return services; }
    public RingBuffer<PacketFrame> history() { return history; }
    public MovementProcessor movement() { return movement; }
    public RotationProcessor rotation() { return rotation; }
    public CombatProcessor combat() { return combat; }
    public VelocityProcessor velocity() { return velocity; }
    public CollisionProcessor collision() { return collision; }
    public LatencyProcessor latency() { return latency; }
    public ActionProcessor action() { return action; }
    public GameplayProcessor gameplay() { return gameplay; }
    public PacketFirewall firewall() { return firewall; }
    public RiskProfile risk() { return risk; }
    public CorrelationEngine correlation() { return correlation; }
    public List<Check> checks() { return checks; }
    public boolean bypass() { return bypass; }
    public void bypass(boolean bypass) { this.bypass = bypass; }
    public boolean flightAllowed() { return flightAllowed; }
    public void flightAllowed(boolean flightAllowed) { this.flightAllowed = flightAllowed; }
    public boolean bedrock() { return bedrock; }
    public boolean bedrockKnown() { return bedrockKnown; }
    public void bedrock(boolean bedrock) { this.bedrock = bedrock; this.bedrockKnown = true; }
    public void bypassCheck(String checkKey) { checkBypasses.add(checkKey.toLowerCase()); }
    public boolean bypasses(String checkKey) { return checkBypasses.contains(checkKey.toLowerCase()); }
}

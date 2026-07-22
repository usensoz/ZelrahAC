package dev.zelrah.anticheat.exemption;

import dev.zelrah.anticheat.check.Check;
import dev.zelrah.anticheat.data.PlayerSession;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.Set;

public final class ExemptionManager {
    private static final Set<String> BEDROCK_UNSAFE = Set.of("speed", "fly", "airjump", "jesus", "step",
            "spider", "phase", "glide", "fastclimb", "strafe", "groundspoof", "vehiclemove", "elytra",
            "killaura", "aimassist", "aimbot", "reach", "hitbox", "criticals", "velocity", "antiknockback",
            "backtrack", "timer", "blink", "scaffold", "tower", "noslow");
    private final Map<UUID, Long> manual = new ConcurrentHashMap<>();
    private final Map<String, BiPredicate<PlayerSession, Check>> custom = new ConcurrentHashMap<>();
    private volatile ExemptionPolicy policy = ExemptionPolicy.DEFAULT;

    public void configure(ExemptionPolicy policy) {
        this.policy = policy == null ? ExemptionPolicy.DEFAULT : policy;
    }

    public void exempt(UUID playerId, Duration duration) {
        manual.put(playerId, System.nanoTime() + duration.toNanos());
    }

    public void register(String id, BiPredicate<PlayerSession, Check> predicate) {
        custom.put(id, predicate);
    }

    public void unregister(String id) {
        custom.remove(id);
    }

    public boolean isExempt(PlayerSession session, Check check) {
        ExemptionPolicy currentPolicy = policy;
        Long until = manual.get(session.playerId());
        if (until != null) {
            if (until > System.nanoTime()) return true;
            manual.remove(session.playerId(), until);
        }
        if (session.bypass() || session.bypasses(check.info().key())) return true;
        if (session.recentlyJoined(currentPolicy.joinMillis()) || session.recentlyTeleported(currentPolicy.teleportMillis())
                || session.recentlyChangedWorld(currentPolicy.worldChangeMillis())) return true;
        if (session.latency().current().packetLoss() > currentPolicy.maximumPacketLoss()) return true;
        if (session.flightAllowed() && check.info().category() == dev.zelrah.anticheat.check.CheckCategory.MOVEMENT) return true;
        if (currentPolicy.exemptBedrockUnsafe() && session.collision().current().bedrock()
                && BEDROCK_UNSAFE.contains(check.info().name().toLowerCase())) return true;
        if (session.latency().current().tps() < check.settings().minimumTps()) return true;
        if (session.latency().current().pingMillis() > check.settings().maximumPing()) return true;
        for (BiPredicate<PlayerSession, Check> predicate : custom.values()) {
            if (predicate.test(session, check)) return true;
        }
        return false;
    }
}

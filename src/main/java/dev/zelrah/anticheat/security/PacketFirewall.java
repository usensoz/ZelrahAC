package dev.zelrah.anticheat.security;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;
import dev.zelrah.anticheat.packet.Vec3;

public final class PacketFirewall {
    public enum Decision { ALLOW, DROP }

    private static final long ONE_SECOND_NANOS = 1_000_000_000L;
    private final PacketFirewallService service;
    private final double[] tokens = new double[PacketCategory.values().length];
    private final long[] refilledAt = new long[tokens.length];
    private double globalTokens;
    private long globalRefilledAt;
    private long accepted;
    private long rateLimited;
    private long invalid;
    private long oversized;
    private long throttledUntil;
    private FirewallReason lastReason = FirewallReason.NONE;

    PacketFirewall(PacketFirewallService service) {
        this.service = service;
    }

    public synchronized Decision inspect(PacketCategory category, long now) {
        PacketFirewallConfig config = service.config();
        if (!config.enabled()) {
            recordAccepted();
            return Decision.ALLOW;
        }
        if (!takeGlobal(config, now)) return rateLimit(FirewallReason.GLOBAL_RATE, now);
        if (!takeCategory(category, config, now)) return rateLimit(FirewallReason.CATEGORY_RATE, now);
        recordAccepted();
        return Decision.ALLOW;
    }

    public synchronized Decision inspectPayload(PayloadType type, int bytes, int characters, long now) {
        PacketFirewallConfig config = service.config();
        if (!config.enabled()) return Decision.ALLOW;
        int maximumCharacters = switch (type) {
            case PLUGIN_MESSAGE -> Integer.MAX_VALUE;
            case BOOK -> config.maximumBookCharacters();
            case SIGN -> config.maximumSignCharacters();
            case COMMAND -> config.maximumCommandCharacters();
        };
        int maximumBytes = type == PayloadType.PLUGIN_MESSAGE ? config.maximumPluginMessageBytes() : Integer.MAX_VALUE;
        if (bytes > maximumBytes || characters > maximumCharacters) {
            oversized++;
            service.oversized();
            lastReason = FirewallReason.OVERSIZED_PAYLOAD;
            throttledUntil = Math.max(throttledUntil, now + ONE_SECOND_NANOS);
            return Decision.DROP;
        }
        return Decision.ALLOW;
    }

    public synchronized Decision validate(PacketFrame frame) {
        PacketFirewallConfig config = service.config();
        if (!config.enabled()) return Decision.ALLOW;
        if (frame.isMovement()) {
            if (frame.movement().positionChanged()) {
                Vec3 position = frame.movement().position();
                if (!position.finite() || Math.abs(position.x()) > config.maximumCoordinate()
                        || Math.abs(position.z()) > config.maximumCoordinate() || Math.abs(position.y()) > config.maximumCoordinate()) {
                    return invalid(FirewallReason.INVALID_POSITION);
                }
            }
            if (frame.movement().rotationChanged() && (!Float.isFinite(frame.movement().yaw())
                    || !Float.isFinite(frame.movement().pitch()) || Math.abs(frame.movement().pitch()) > 90.0001F)) {
                return invalid(FirewallReason.INVALID_ROTATION);
            }
        }
        if (frame.kind() == PacketKind.ATTACK && frame.action().entityId() < 0) return invalid(FirewallReason.INVALID_ACTION);
        if (frame.kind() == PacketKind.BLOCK_PLACE || frame.kind() == PacketKind.BLOCK_DIG) {
            if (Math.abs(frame.action().blockX()) > config.maximumCoordinate()
                    || Math.abs(frame.action().blockZ()) > config.maximumCoordinate()
                    || Math.abs(frame.action().blockY()) > 2_048 || frame.action().face() < -1 || frame.action().face() > 5) {
                return invalid(FirewallReason.INVALID_ACTION);
            }
        }
        return Decision.ALLOW;
    }

    public synchronized PacketFirewallSnapshot snapshot(long now) {
        return new PacketFirewallSnapshot(accepted, rateLimited, invalid, oversized, lastReason, now < throttledUntil);
    }

    private boolean takeGlobal(PacketFirewallConfig config, long now) {
        double capacity = config.globalPacketsPerSecond() * config.burstMultiplier();
        if (globalRefilledAt == 0) {
            globalRefilledAt = now;
            globalTokens = capacity;
        } else {
            globalTokens = refill(globalTokens, capacity, config.globalPacketsPerSecond(), now - globalRefilledAt);
            globalRefilledAt = now;
        }
        if (globalTokens < 1.0) return false;
        globalTokens -= 1.0;
        return true;
    }

    private boolean takeCategory(PacketCategory category, PacketFirewallConfig config, long now) {
        int index = category.ordinal();
        int rate = config.rate(category);
        double capacity = rate * config.burstMultiplier();
        if (refilledAt[index] == 0) {
            refilledAt[index] = now;
            tokens[index] = capacity;
        } else {
            tokens[index] = refill(tokens[index], capacity, rate, now - refilledAt[index]);
            refilledAt[index] = now;
        }
        if (tokens[index] < 1.0) return false;
        tokens[index] -= 1.0;
        return true;
    }

    private static double refill(double tokens, double capacity, int rate, long elapsed) {
        if (elapsed <= 0) return Math.min(tokens, capacity);
        return Math.min(capacity, tokens + elapsed * (rate / (double) ONE_SECOND_NANOS));
    }

    private Decision rateLimit(FirewallReason reason, long now) {
        rateLimited++;
        service.rateLimited();
        lastReason = reason;
        throttledUntil = Math.max(throttledUntil, now + ONE_SECOND_NANOS);
        return Decision.DROP;
    }

    private Decision invalid(FirewallReason reason) {
        invalid++;
        service.invalid();
        lastReason = reason;
        return Decision.DROP;
    }

    private void recordAccepted() {
        accepted++;
        service.accepted();
    }
}

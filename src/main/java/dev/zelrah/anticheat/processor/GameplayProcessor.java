package dev.zelrah.anticheat.processor;

import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class GameplayProcessor {
    private static final int BUCKETS = 20;
    private static final long BUCKET_NANOS = 500_000_000L;
    private final long[] epochs = new long[BUCKETS];
    private final int[] movement = new int[BUCKETS];
    private final int[] actions = new int[BUCKETS];
    private final int[] attacks = new int[BUCKETS];
    private final int[] placements = new int[BUCKETS];
    private final int[] digs = new int[BUCKETS];
    private final int[] airborne = new int[BUCKETS];
    private final int[] bursts = new int[BUCKETS];
    private final double[] distance = new double[BUCKETS];
    private final double[] horizontal = new double[BUCKETS];
    private long firstObservation;
    private long lastPacket;
    private long lagGapUntil;

    public void process(PacketFrame frame, MovementSnapshot movementSnapshot) {
        long now = frame.nanoTime();
        if (firstObservation == 0) firstObservation = now;
        long epoch = Math.floorDiv(now, BUCKET_NANOS);
        int index = Math.floorMod(epoch, BUCKETS);
        if (epochs[index] != epoch) reset(index, epoch);

        if (lastPacket != 0) {
            long interval = now - lastPacket;
            if (interval > 250_000_000L) lagGapUntil = now + 1_000_000_000L;
            else if (now < lagGapUntil && interval >= 0 && interval < 8_000_000L) bursts[index]++;
        }
        lastPacket = now;

        if (frame.isMovement()) {
            movement[index]++;
            if (frame.movement().positionChanged()) {
                distance[index] += Math.sqrt(movementSnapshot.delta().lengthSquared());
                horizontal[index] += movementSnapshot.horizontal();
                if (!movementSnapshot.clientGround()) airborne[index]++;
            }
            return;
        }
        actions[index]++;
        if (frame.kind() == PacketKind.ATTACK) attacks[index]++;
        else if (frame.kind() == PacketKind.BLOCK_PLACE) placements[index]++;
        else if (frame.kind() == PacketKind.BLOCK_DIG) digs[index]++;
    }

    public GameplaySnapshot current(long now) {
        if (firstObservation == 0) return GameplaySnapshot.ZERO;
        long currentEpoch = Math.floorDiv(now, BUCKET_NANOS);
        int movements = 0;
        int actionCount = 0;
        int attackCount = 0;
        int placementCount = 0;
        int digCount = 0;
        int airCount = 0;
        int burstCount = 0;
        double travelled = 0;
        double horizontalTotal = 0;
        for (int i = 0; i < BUCKETS; i++) {
            long age = currentEpoch - epochs[i];
            if (age < 0 || age >= BUCKETS) continue;
            movements += movement[i];
            actionCount += actions[i];
            attackCount += attacks[i];
            placementCount += placements[i];
            digCount += digs[i];
            airCount += airborne[i];
            burstCount += bursts[i];
            travelled += distance[i];
            horizontalTotal += horizontal[i];
        }
        double observed = Math.min(10.0, Math.max(0.5, (now - firstObservation) / 1_000_000_000.0));
        double movementRate = movements / observed;
        double actionRate = actionCount / observed;
        double attackRate = attackCount / observed;
        double placementRate = placementCount / observed;
        double digRate = digCount / observed;
        double distanceRate = travelled / observed;
        double airRatio = movements == 0 ? 0 : airCount / (double) movements;
        double burstRatio = movements + actionCount == 0 ? 0 : burstCount / (double) (movements + actionCount);
        GameplayStyle style = classify(movementRate, actionRate, attackRate, placementRate, digRate, distanceRate);
        return new GameplaySnapshot(style, movementRate, actionRate, attackRate, placementRate, digRate,
                distanceRate, movements == 0 ? 0 : horizontalTotal / movements, airRatio, burstRatio,
                (int) Math.ceil(observed));
    }

    private void reset(int index, long epoch) {
        epochs[index] = epoch;
        movement[index] = 0;
        actions[index] = 0;
        attacks[index] = 0;
        placements[index] = 0;
        digs[index] = 0;
        airborne[index] = 0;
        bursts[index] = 0;
        distance[index] = 0;
        horizontal[index] = 0;
    }

    private static GameplayStyle classify(double movement, double actions, double attacks, double placements,
                                           double digs, double distance) {
        if (movement < 1.0 && actions < 0.25) return GameplayStyle.IDLE;
        if (attacks >= 0.8 && attacks >= placements && attacks >= digs) return GameplayStyle.PVP;
        if (placements >= 0.8 && placements > attacks && placements >= digs) return GameplayStyle.BUILDER;
        if (digs >= 0.8 && digs > attacks && digs > placements) return GameplayStyle.MINER;
        if (movement >= 12.0 && actions < 0.5 && distance >= 1.0) return GameplayStyle.EXPLORER;
        return GameplayStyle.MIXED;
    }
}

package dev.zelrah.anticheat.packet;

public record PacketFrame(long sequence, long nanoTime, PacketKind kind, MovementData movement,
                          ActionData action, TransactionData transaction, Vec3 velocity, double scalar) {
    public PacketFrame {
        if (kind == null) throw new IllegalArgumentException("kind");
        movement = movement == null ? MovementData.flying(false) : movement;
        action = action == null ? ActionData.NONE : action;
        transaction = transaction == null ? TransactionData.NONE : transaction;
        velocity = velocity == null ? Vec3.ZERO : velocity;
    }

    public static PacketFrame movement(long sequence, long nanoTime, PacketKind kind, MovementData data) {
        return new PacketFrame(sequence, nanoTime, kind, data, null, null, null, 0.0);
    }

    public static PacketFrame action(long sequence, long nanoTime, PacketKind kind, ActionData data) {
        return new PacketFrame(sequence, nanoTime, kind, null, data, null, null, 0.0);
    }

    public static PacketFrame transaction(long sequence, long nanoTime, PacketKind kind, long id, boolean accepted) {
        return new PacketFrame(sequence, nanoTime, kind, null, null, new TransactionData(id, accepted), null, 0.0);
    }

    public static PacketFrame velocity(long sequence, long nanoTime, PacketKind kind, Vec3 velocity) {
        return new PacketFrame(sequence, nanoTime, kind, null, null, null, velocity, 0.0);
    }

    public static PacketFrame scalar(long sequence, long nanoTime, PacketKind kind, double value) {
        return new PacketFrame(sequence, nanoTime, kind, null, null, null, null, value);
    }

    public boolean isMovement() {
        return kind == PacketKind.MOVE || kind == PacketKind.ROTATION || kind == PacketKind.MOVE_ROTATION
                || kind == PacketKind.FLYING || kind == PacketKind.VEHICLE_MOVE;
    }
}

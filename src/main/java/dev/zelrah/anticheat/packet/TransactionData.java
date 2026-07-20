package dev.zelrah.anticheat.packet;

public record TransactionData(long id, boolean accepted) {
    public static final TransactionData NONE = new TransactionData(0L, false);
}

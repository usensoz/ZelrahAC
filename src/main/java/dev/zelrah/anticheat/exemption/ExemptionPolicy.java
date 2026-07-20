package dev.zelrah.anticheat.exemption;

public record ExemptionPolicy(long joinMillis, long teleportMillis, long worldChangeMillis,
                              double maximumPacketLoss, boolean exemptBedrockUnsafe) {
    public static final ExemptionPolicy DEFAULT = new ExemptionPolicy(2000, 1500, 2000, 0.15, true);
}

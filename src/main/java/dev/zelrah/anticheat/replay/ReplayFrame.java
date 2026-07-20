package dev.zelrah.anticheat.replay;

import dev.zelrah.anticheat.packet.PacketFrame;

public record ReplayFrame(long offsetNanos, PacketFrame packet) {
}

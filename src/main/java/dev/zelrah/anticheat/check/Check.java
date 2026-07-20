package dev.zelrah.anticheat.check;

import dev.zelrah.anticheat.packet.PacketFrame;

public interface Check {
    CheckInfo info();

    CheckSettings settings();

    void settings(CheckSettings settings);

    void handle(PacketFrame frame, CheckContext context);

    double buffer();

    double violationLevel();
}

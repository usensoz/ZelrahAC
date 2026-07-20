package dev.zelrah.anticheat.checks.player;

import dev.zelrah.anticheat.check.*;
import dev.zelrah.anticheat.packet.PacketFrame;
import dev.zelrah.anticheat.packet.PacketKind;

public final class PingSpoofA extends AbstractCheck {
    private long lastResponseId = Long.MIN_VALUE;
    public PingSpoofA() { super("PingSpoof", "A", CheckCategory.PLAYER, "Invalid transaction acknowledgement ordering"); }
    protected CheckResult evaluate(PacketFrame frame, CheckContext c) {
        if (frame.kind() != PacketKind.TRANSACTION_RESPONSE) return pass();
        long id = frame.transaction().id();
        boolean duplicate = id == lastResponseId;
        lastResponseId = id;
        return duplicate && c.latency().outstandingTransactions() > 2
                ? fail(0.6, 64, "duplicate transaction id=" + id + " outstanding=" + c.latency().outstandingTransactions()) : pass();
    }
}

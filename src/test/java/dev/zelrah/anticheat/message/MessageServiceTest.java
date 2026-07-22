package dev.zelrah.anticheat.message;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessageServiceTest {
    @Test
    void userValuesCannotInjectAnotherPlaceholder() {
        String rendered = MessageService.replacePlaceholders(
                "%player% was punished by %actor%: %reason%",
                Map.of("player", "Tester", "actor", "Moderator", "reason", "%actor% <red>fake</red>"));

        assertEquals("Tester was punished by Moderator: %actor% \\<red>fake\\</red>", rendered);
    }

    @Test
    void adjacentLiteralPercentIsPreserved() {
        assertEquals("loss=12.5%", MessageService.replacePlaceholders(
                "loss=%loss%%", Map.of("loss", "12.5")));
    }
}

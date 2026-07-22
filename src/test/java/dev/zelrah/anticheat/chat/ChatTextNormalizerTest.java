package dev.zelrah.anticheat.chat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatTextNormalizerTest {
    @Test
    void foldsTurkishCharactersLeetAndPunctuationWithoutLosingBoundaries() {
        ChatTextNormalizer.NormalizedText normalized = ChatTextNormalizer.normalize("  ŞİİİK.TİR @mk  ");

        assertEquals("siiik tir amk", normalized.canonical());
        assertEquals("siiiktir amk", normalized.punctuationCompact());
        assertEquals("siktir amk", normalized.foldedPunctuationCompact());
        assertEquals(3, normalized.maximumCharacterRun());
    }

    @Test
    void analysisInputIsBounded() {
        ChatTextNormalizer.NormalizedText normalized = ChatTextNormalizer.normalize("a".repeat(2_000));

        assertTrue(normalized.canonical().length() <= 256);
        assertEquals(256, normalized.maximumCharacterRun());
    }
}

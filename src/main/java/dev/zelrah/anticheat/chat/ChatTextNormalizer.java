package dev.zelrah.anticheat.chat;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Produces a bounded, formatting-free representation for chat analysis. It deliberately keeps
 * word boundaries so short prohibited terms cannot match innocent substrings.
 */
public final class ChatTextNormalizer {
    private static final int MAX_ANALYZED_CHARACTERS = 256;

    private ChatTextNormalizer() { }

    public static NormalizedText normalize(String input) {
        if (input == null || input.isBlank()) return NormalizedText.EMPTY;
        String bounded = input.length() <= MAX_ANALYZED_CHARACTERS
                ? input : input.substring(0, MAX_ANALYZED_CHARACTERS);
        String decomposed = Normalizer.normalize(bounded, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        StringBuilder canonical = new StringBuilder(decomposed.length());
        StringBuilder punctuationCompact = new StringBuilder(decomposed.length());
        boolean canonicalBoundary = false;
        boolean compactBoundary = false;
        char previous = 0;
        int run = 0;
        int maximumRun = 0;

        for (int index = 0; index < decomposed.length();) {
            int codePoint = decomposed.codePointAt(index);
            index += Character.charCount(codePoint);
            int category = Character.getType(codePoint);
            if (category == Character.NON_SPACING_MARK || category == Character.COMBINING_SPACING_MARK) continue;

            char mapped = map(codePoint);
            if (mapped != 0) {
                appendBoundary(canonical, canonicalBoundary);
                appendBoundary(punctuationCompact, compactBoundary);
                canonicalBoundary = false;
                compactBoundary = false;
                canonical.append(mapped);
                punctuationCompact.append(mapped);
                if (mapped == previous) run++; else { previous = mapped; run = 1; }
                if (run > maximumRun) maximumRun = run;
                continue;
            }

            canonicalBoundary = canonical.length() > 0;
            if (Character.isWhitespace(codePoint)) compactBoundary = punctuationCompact.length() > 0;
            previous = 0;
            run = 0;
        }

        String canonicalText = trimTrailingSpace(canonical);
        String compactText = trimTrailingSpace(punctuationCompact);
        return new NormalizedText(canonicalText, compactText, foldRepeats(canonicalText),
                foldRepeats(compactText), maximumRun);
    }

    private static char map(int codePoint) {
        return switch (codePoint) {
            case 'ı' -> 'i';
            case '@', '4' -> 'a';
            case '3' -> 'e';
            case '!', '1' -> 'i';
            case '0' -> 'o';
            case '$', '5' -> 's';
            case '7' -> 't';
            default -> Character.isLetterOrDigit(codePoint) && codePoint <= Character.MAX_VALUE
                    ? (char) codePoint : 0;
        };
    }

    private static void appendBoundary(StringBuilder builder, boolean boundary) {
        if (boundary && builder.length() > 0 && builder.charAt(builder.length() - 1) != ' ') builder.append(' ');
    }

    private static String trimTrailingSpace(StringBuilder builder) {
        int length = builder.length();
        while (length > 0 && builder.charAt(length - 1) == ' ') length--;
        return length == builder.length() ? builder.toString() : builder.substring(0, length);
    }

    private static String foldRepeats(String input) {
        if (input.isEmpty()) return input;
        StringBuilder result = new StringBuilder(input.length());
        char previous = 0;
        for (int index = 0; index < input.length(); index++) {
            char current = input.charAt(index);
            if (current == previous && current != ' ') continue;
            result.append(current);
            previous = current;
        }
        return result.toString();
    }

    public record NormalizedText(String canonical, String punctuationCompact,
                                 String foldedCanonical, String foldedPunctuationCompact,
                                 int maximumCharacterRun) {
        private static final NormalizedText EMPTY = new NormalizedText("", "", "", "", 0);
    }
}

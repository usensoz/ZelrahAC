package dev.zelrah.anticheat.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Low-allocation per-player chat analysis. Profiles are synchronized individually because legacy
 * and modern chat implementations may deliver messages concurrently on different async threads.
 */
public final class ChatSecurityService {
    private static final int HISTORY_SIZE = 4;
    private static final int TIMESTAMP_CAPACITY = 64;
    private final ConcurrentHashMap<UUID, Profile> profiles = new ConcurrentHashMap<>();
    private volatile State state = State.disabled();

    public void configure(ChatSecurityConfig config) {
        state = new State(config, compileTerms(config.profanity().words()));
        if (!config.enabled()) profiles.clear();
    }

    public ChatDecision analyze(UUID playerId, String message, long nowNanos) {
        State current = state;
        if (!current.config.enabled() || playerId == null || message == null) return ChatDecision.allow();
        ChatTextNormalizer.NormalizedText normalized = ChatTextNormalizer.normalize(message);
        if (normalized.canonical().isEmpty()) return ChatDecision.allow();
        return profiles.computeIfAbsent(playerId, ignored -> new Profile())
                .analyze(message, normalized, nowNanos, current);
    }

    public ChatSecuritySnapshot snapshot(UUID playerId, long nowNanos) {
        Profile profile = profiles.get(playerId);
        return profile == null ? ChatSecuritySnapshot.EMPTY : profile.snapshot(nowNanos, state.config);
    }

    public boolean staffAlertsEnabled() {
        return state.config.actions().staffAlerts();
    }

    public String automaticMuteReason(ChatDecision decision) {
        ChatViolationType primary = decision.primaryType();
        String type = primary == null ? "sohbet kuralı" : switch (primary) {
            case FLOOD -> "aşırı mesaj gönderimi";
            case SPAM -> "tekrarlı mesaj";
            case PROFANITY -> "küfür";
        };
        return state.config.actions().muteReason().replace("%type%", type);
    }

    public long automaticMuteSeconds() {
        return state.config.actions().automaticMuteSeconds();
    }

    public void remove(UUID playerId) {
        profiles.remove(playerId);
    }

    public void clear() {
        profiles.clear();
    }

    public int profileCount() {
        return profiles.size();
    }

    private static String[] compileTerms(List<String> configured) {
        ArrayList<String> result = new ArrayList<>(configured.size());
        for (String raw : configured) {
            ChatTextNormalizer.NormalizedText normalized = ChatTextNormalizer.normalize(raw);
            String term = normalized.foldedPunctuationCompact().replace(" ", "");
            if (term.length() >= 2 && term.length() <= 32 && !result.contains(term)) result.add(term);
        }
        return result.toArray(String[]::new);
    }

    private record State(ChatSecurityConfig config, String[] prohibitedTerms) {
        private static State disabled() {
            ChatSecurityConfig.Flood flood = new ChatSecurityConfig.Flood(500, 1, 5_000, 7, 4, 1, .4, 4);
            ChatSecurityConfig.Spam spam = new ChatSecurityConfig.Spam(20_000, .9, 8, 4, 1, .2, 3);
            ChatSecurityConfig.Profanity profanity = new ChatSecurityConfig.Profanity(false, List.of(), 3, 1, .1, 3);
            ChatSecurityConfig.Actions actions = new ChatSecurityConfig.Actions(false, 600, 1_500, 90_000,
                    false, "Tekrarlanan sohbet ihlali: %type%");
            return new State(new ChatSecurityConfig(false, true, flood, spam, profanity, actions), new String[0]);
        }
    }

    private static final class Profile {
        private final long[] messageTimes = new long[TIMESTAMP_CAPACITY];
        private final MessageSignature[] messages = new MessageSignature[HISTORY_SIZE];
        private final DecayingScore flood = new DecayingScore();
        private final DecayingScore spam = new DecayingScore();
        private final DecayingScore profanity = new DecayingScore();
        private int timeIndex;
        private int timeSize;
        private int messageIndex;
        private int messageSize;
        private long lastMessageNanos = Long.MIN_VALUE;
        private long lastWarningNanos = Long.MIN_VALUE;
        private long automaticMuteCooldownNanos = Long.MIN_VALUE;
        private long blockedMessages;
        private int rapidStreak;

        private synchronized ChatDecision analyze(String original, ChatTextNormalizer.NormalizedText text,
                                                   long now, State state) {
            ChatSecurityConfig config = state.config;
            ChatSecurityConfig.Flood floodConfig = config.flood();
            ChatSecurityConfig.Spam spamConfig = config.spam();
            ChatSecurityConfig.Profanity profanityConfig = config.profanity();
            ChatSecurityConfig.Actions actions = config.actions();
            long resetNanos = millisToNanos(actions.incidentResetMillis());

            int recentMessages = recordTimestampAndCount(now, millisToNanos(floodConfig.windowMillis()));
            long sinceLast = elapsed(now, lastMessageNanos);
            boolean rapidInterval = lastMessageNanos != Long.MIN_VALUE
                    && sinceLast < millisToNanos(floodConfig.minimumIntervalMillis());
            if (rapidInterval) {
                if (rapidStreak < 1_000) rapidStreak++;
            } else {
                rapidStreak = 0;
            }
            boolean rapid = rapidStreak > floodConfig.rapidBurstAllowance();
            boolean windowExceeded = recentMessages > floodConfig.maximumMessages();
            lastMessageNanos = now;

            int mask = 0;
            if (rapid || windowExceeded) {
                double severity = 1.0;
                if (rapid && floodConfig.minimumIntervalMillis() > 0) {
                    double ratio = 1.0 - sinceLast / (double) millisToNanos(floodConfig.minimumIntervalMillis());
                    severity += Math.max(0.0, Math.min(0.35, ratio * 0.35));
                }
                if (windowExceeded) severity += Math.min(0.35,
                        (recentMessages - floodConfig.maximumMessages()) * 0.08);
                flood.add(now, floodConfig.increment() * severity, floodConfig.decayPerSecond(), resetNanos);
                mask |= bit(ChatViolationType.FLOOD);
            } else {
                flood.decay(now, floodConfig.decayPerSecond(), resetNanos);
            }

            MessageSignature signature = MessageSignature.create(text.canonical(), now);
            double similarity = highestSimilarity(signature, millisToNanos(spamConfig.duplicateWindowMillis()), now);
            boolean repeatedCharacters = text.maximumCharacterRun() > spamConfig.repeatedCharacterLimit();
            boolean similar = similarity >= spamConfig.similarityThreshold();
            if (similar || repeatedCharacters) {
                double severity = similar ? 1.0 + Math.min(0.25, Math.max(0.0, similarity - spamConfig.similarityThreshold())) : 0.75;
                if (repeatedCharacters) severity += 0.15;
                spam.add(now, spamConfig.increment() * severity, spamConfig.decayPerSecond(), resetNanos);
                mask |= bit(ChatViolationType.SPAM);
            } else {
                spam.decay(now, spamConfig.decayPerSecond(), resetNanos);
            }
            remember(signature);

            boolean prohibited = profanityConfig.enabled() && containsProhibited(text, state.prohibitedTerms);
            if (prohibited) {
                profanity.add(now, profanityConfig.increment(), profanityConfig.decayPerSecond(), resetNanos);
                mask |= bit(ChatViolationType.PROFANITY);
            } else {
                profanity.decay(now, profanityConfig.decayPerSecond(), resetNanos);
            }

            if (mask == 0) return ChatDecision.allow();
            ChatViolationType primary = primaryType(config, mask);
            ChatViolationType eligibleType = eligibleType(config, mask);
            if (eligibleType != null) primary = eligibleType;
            DecayingScore selected = score(primary);
            double threshold = threshold(config, primary);
            boolean eligible = eligibleType != null;
            double selectedValue = selected.value;
            int selectedIncidents = selected.incidents;
            boolean mute = actions.automaticMute() && eligible && now >= automaticMuteCooldownNanos;
            if (mute) {
                automaticMuteCooldownNanos = saturatingAdd(now, millisToNanos(actions.automaticMuteSeconds() * 1_000L));
                flood.reset();
                spam.reset();
                profanity.reset();
            }

            boolean blocked = config.cancelSuspiciousMessages();
            if (blocked) blockedMessages++;
            boolean warning = !mute && elapsed(now, lastWarningNanos) >= millisToNanos(actions.warningCooldownMillis());
            if (warning) lastWarningNanos = now;
            return new ChatDecision(mask, blocked, warning, mute, primary, selectedValue, threshold,
                    selectedIncidents, excerpt(original));
        }

        private synchronized ChatSecuritySnapshot snapshot(long now, ChatSecurityConfig config) {
            long reset = millisToNanos(config.actions().incidentResetMillis());
            flood.decay(now, config.flood().decayPerSecond(), reset);
            spam.decay(now, config.spam().decayPerSecond(), reset);
            profanity.decay(now, config.profanity().decayPerSecond(), reset);
            return new ChatSecuritySnapshot(flood.value, flood.incidents, spam.value, spam.incidents,
                    profanity.value, profanity.incidents, blockedMessages);
        }

        private int recordTimestampAndCount(long now, long window) {
            messageTimes[timeIndex] = now;
            timeIndex = (timeIndex + 1) % messageTimes.length;
            if (timeSize < messageTimes.length) timeSize++;
            int count = 0;
            for (int index = 0; index < timeSize; index++) {
                if (elapsed(now, messageTimes[index]) <= window) count++;
            }
            return count;
        }

        private double highestSimilarity(MessageSignature current, long window, long now) {
            double highest = 0.0;
            for (int index = 0; index < messageSize; index++) {
                MessageSignature previous = messages[index];
                if (previous == null || elapsed(now, previous.time) > window) continue;
                double similarity = current.similarity(previous);
                if (similarity > highest) highest = similarity;
            }
            return highest;
        }

        private void remember(MessageSignature signature) {
            messages[messageIndex] = signature;
            messageIndex = (messageIndex + 1) % messages.length;
            if (messageSize < messages.length) messageSize++;
        }

        private ChatViolationType primaryType(ChatSecurityConfig config, int mask) {
            ChatViolationType selected = ChatViolationType.FLOOD;
            double highest = -1.0;
            for (ChatViolationType type : ChatViolationType.values()) {
                if ((mask & bit(type)) == 0) continue;
                double ratio = score(type).value / threshold(config, type);
                if (ratio > highest) { highest = ratio; selected = type; }
            }
            return selected;
        }

        private ChatViolationType eligibleType(ChatSecurityConfig config, int mask) {
            ChatViolationType selected = null;
            double highest = -1.0;
            for (ChatViolationType type : ChatViolationType.values()) {
                if ((mask & bit(type)) == 0) continue;
                DecayingScore candidate = score(type);
                double required = threshold(config, type);
                if (candidate.value < required || candidate.incidents < minimumIncidents(config, type)) continue;
                double ratio = candidate.value / required;
                if (ratio > highest) { highest = ratio; selected = type; }
            }
            return selected;
        }

        private DecayingScore score(ChatViolationType type) {
            return switch (type) {
                case FLOOD -> flood;
                case SPAM -> spam;
                case PROFANITY -> profanity;
            };
        }
    }

    private static final class DecayingScore {
        private double value;
        private int incidents;
        private long lastUpdate = Long.MIN_VALUE;
        private long lastIncident = Long.MIN_VALUE;

        private void add(long now, double amount, double decayPerSecond, long resetWindow) {
            decay(now, decayPerSecond, resetWindow);
            if (lastIncident != Long.MIN_VALUE && elapsed(now, lastIncident) > resetWindow) incidents = 0;
            value = Math.min(1_000.0, value + amount);
            if (incidents < 1_000_000) incidents++;
            lastIncident = now;
        }

        private void decay(long now, double decayPerSecond, long resetWindow) {
            if (lastUpdate != Long.MIN_VALUE) {
                long elapsed = elapsed(now, lastUpdate);
                value = Math.max(0.0, value - elapsed / 1_000_000_000.0 * decayPerSecond);
            }
            if (lastIncident != Long.MIN_VALUE && elapsed(now, lastIncident) > resetWindow) incidents = 0;
            lastUpdate = now;
        }

        private void reset() {
            value = 0.0;
            incidents = 0;
            lastIncident = Long.MIN_VALUE;
        }
    }

    private record MessageSignature(String text, long hash, long gramsLow, long gramsHigh, long time) {
        private static MessageSignature create(String text, long time) {
            long hash = 0xcbf29ce484222325L;
            long low = 0L;
            long high = 0L;
            for (int index = 0; index < text.length(); index++) {
                hash ^= text.charAt(index);
                hash *= 0x100000001b3L;
                int first = text.charAt(index);
                int second = index + 1 < text.length() ? text.charAt(index + 1) : 0;
                int third = index + 2 < text.length() ? text.charAt(index + 2) : 0;
                long gram = mix(first * 65_537L + second * 257L + third);
                int bit = (int) (gram & 127L);
                if (bit < 64) low |= 1L << bit; else high |= 1L << (bit - 64);
            }
            return new MessageSignature(text, hash, low, high, time);
        }

        private double similarity(MessageSignature other) {
            if (hash == other.hash && text.equals(other.text)) return 1.0;
            int shortest = Math.min(text.length(), other.text.length());
            int longest = Math.max(text.length(), other.text.length());
            if (shortest < 4 || longest == 0 || shortest / (double) longest < 0.72) return 0.0;
            int ownBits = Long.bitCount(gramsLow) + Long.bitCount(gramsHigh);
            int otherBits = Long.bitCount(other.gramsLow) + Long.bitCount(other.gramsHigh);
            if (ownBits + otherBits == 0) return 0.0;
            int shared = Long.bitCount(gramsLow & other.gramsLow) + Long.bitCount(gramsHigh & other.gramsHigh);
            double dice = shared * 2.0 / (ownBits + otherBits);
            return dice * Math.sqrt(shortest / (double) longest);
        }

        private static long mix(long value) {
            value ^= value >>> 33;
            value *= 0xff51afd7ed558ccdL;
            value ^= value >>> 33;
            value *= 0xc4ceb9fe1a85ec53L;
            return value ^ value >>> 33;
        }
    }

    private static boolean containsProhibited(ChatTextNormalizer.NormalizedText text, String[] terms) {
        if (terms.length == 0) return false;
        return containsWord(text.foldedCanonical(), terms)
                || containsWord(text.foldedPunctuationCompact(), terms)
                || containsSpelledSequence(text.foldedCanonical(), terms);
    }

    private static boolean containsWord(String input, String[] terms) {
        int start = 0;
        while (start < input.length()) {
            while (start < input.length() && input.charAt(start) == ' ') start++;
            int end = start;
            while (end < input.length() && input.charAt(end) != ' ') end++;
            if (end > start) {
                for (String term : terms) if (matchesToken(input, start, end, term)) return true;
            }
            start = end + 1;
        }
        return false;
    }

    private static boolean containsSpelledSequence(String input, String[] terms) {
        StringBuilder sequence = null;
        int start = 0;
        while (start < input.length()) {
            while (start < input.length() && input.charAt(start) == ' ') start++;
            int end = start;
            while (end < input.length() && input.charAt(end) != ' ') end++;
            int length = end - start;
            if (length == 1) {
                if (sequence == null) sequence = new StringBuilder(12);
                sequence.append(input.charAt(start));
                if (sequence.length() <= 32) {
                    for (String term : terms) if (sequence.toString().equals(term)) return true;
                }
            } else if (length > 1) {
                if (sequence != null) sequence.setLength(0);
            }
            start = end + 1;
        }
        return false;
    }

    private static boolean matchesToken(String input, int start, int end, String term) {
        int length = end - start;
        if (length < term.length()) return false;
        for (int index = 0; index < term.length(); index++) {
            if (input.charAt(start + index) != term.charAt(index)) return false;
        }
        return length == term.length() || term.length() >= 4;
    }

    private static int bit(ChatViolationType type) {
        return 1 << type.ordinal();
    }

    private static double threshold(ChatSecurityConfig config, ChatViolationType type) {
        return switch (type) {
            case FLOOD -> config.flood().bufferThreshold();
            case SPAM -> config.spam().bufferThreshold();
            case PROFANITY -> config.profanity().bufferThreshold();
        };
    }

    private static int minimumIncidents(ChatSecurityConfig config, ChatViolationType type) {
        return switch (type) {
            case FLOOD -> config.flood().minimumIncidents();
            case SPAM -> config.spam().minimumIncidents();
            case PROFANITY -> config.profanity().minimumIncidents();
        };
    }

    private static long millisToNanos(long millis) {
        if (millis <= 0) return 0;
        return millis > Long.MAX_VALUE / 1_000_000L ? Long.MAX_VALUE : millis * 1_000_000L;
    }

    private static long elapsed(long now, long before) {
        if (before == Long.MIN_VALUE || now < before) return Long.MAX_VALUE;
        return now - before;
    }

    private static long saturatingAdd(long left, long right) {
        if (right > 0 && left > Long.MAX_VALUE - right) return Long.MAX_VALUE;
        return left + right;
    }

    private static String excerpt(String input) {
        String singleLine = input.replace('\n', ' ').replace('\r', ' ').trim();
        return singleLine.length() <= 96 ? singleLine : singleLine.substring(0, 96) + "…";
    }
}

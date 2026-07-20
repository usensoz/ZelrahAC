package dev.zelrah.anticheat.replay;

import java.util.List;

public final class ReplaySession {
    private final List<ReplayFrame> frames;
    private int cursor;
    private long elapsedNanos;

    public ReplaySession(List<ReplayFrame> frames) {
        this.frames = List.copyOf(frames);
    }

    public List<ReplayFrame> advance(long deltaNanos) {
        elapsedNanos += Math.max(0, deltaNanos);
        int start = cursor;
        while (cursor < frames.size() && frames.get(cursor).offsetNanos() <= elapsedNanos) cursor++;
        return frames.subList(start, cursor);
    }

    public boolean finished() { return cursor >= frames.size(); }
    public int size() { return frames.size(); }
    public int cursor() { return cursor; }
}

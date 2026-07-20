package dev.zelrah.anticheat.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

public final class RingBuffer<T> {
    private final Object[] values;
    private int cursor;
    private int size;

    public RingBuffer(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.values = new Object[capacity];
    }

    public synchronized void add(T value) {
        values[cursor] = value;
        cursor = (cursor + 1) % values.length;
        if (size < values.length) size++;
    }

    @SuppressWarnings("unchecked")
    public synchronized List<T> snapshot(Predicate<T> filter) {
        List<T> result = new ArrayList<>(size);
        int start = (cursor - size + values.length) % values.length;
        for (int i = 0; i < size; i++) {
            T value = (T) values[(start + i) % values.length];
            if (value != null && filter.test(value)) result.add(value);
        }
        return List.copyOf(result);
    }

    public synchronized int size() {
        return size;
    }

    @SuppressWarnings("unchecked")
    public synchronized T closest(ToLongFunction<T> timestamp, long target) {
        T closest = null;
        long best = Long.MAX_VALUE;
        int start = (cursor - size + values.length) % values.length;
        for (int i = 0; i < size; i++) {
            T value = (T) values[(start + i) % values.length];
            if (value == null) continue;
            long distance = Math.abs(timestamp.applyAsLong(value) - target);
            if (distance < best) { best = distance; closest = value; }
        }
        return closest;
    }
}

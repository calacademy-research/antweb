package org.calacademy.antweb;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The localities a taxon map draws when the taxon has more than the map can draw (Map.MAXMAPPOINTS): an even sample of
 * all of them, not the first ones the table returns (2026-12-21: the Formicinae map showed the first 5,000 localities
 * in table order, which left Australia empty). Each distinct pair of coordinates is one locality; the sample keeps
 * the localities whose coordinates hash lowest, so every locality has the same chance wherever it comes in the table,
 * the same data always gives the same map, and memory holds the cap's worth of items plus one number per locality.
 * No database and no server settings: tested by test/org/calacademy/antweb/TaxonPagesTest.java.
 */
public final class MapSample<T> {

    private static final class Entry<T> {
        final long key;
        final long hash;
        final int order;
        final T item;
        Entry(long key, int order, T item) { this.key = key; this.hash = mix(key); this.order = order; this.item = item; }
    }

    private final int max;
    private final HashSet<Long> seen = new HashSet<>();
    private final HashMap<Long, T> keptItems = new HashMap<>();
    // the kept entry with the highest hash on top: it leaves when a lower one arrives
    private final PriorityQueue<Entry<T>> kept = new PriorityQueue<>(
        Comparator.comparingLong((Entry<T> e) -> e.hash).thenComparingInt(e -> e.order).reversed());

    public MapSample(int max) {
        this.max = Math.max(1, max);
    }

    private static long key(float lon, float lat) {
        return ((long) Float.floatToIntBits(lon) << 32) | (Float.floatToIntBits(lat) & 0xffffffffL);
    }

    /** True when a record at these coordinates was offered before (so the caller need not build its item). */
    public boolean contains(float lon, float lat) {
        return seen.contains(key(lon, lat));
    }

    /** The item kept for these coordinates: null when none was offered there, or when the sample dropped it. */
    public T item(float lon, float lat) {
        return keptItems.get(key(lon, lat));
    }

    /** One record at these coordinates. True when the locality is new (false: seen before, nothing kept). */
    public boolean offer(float lon, float lat, T item) {
        long key = key(lon, lat);
        if (!seen.add(key)) return false;
        Entry<T> entry = new Entry<>(key, seen.size(), item);
        if (kept.size() < max) {
            kept.add(entry);
            keptItems.put(key, item);
        } else if (entry.hash < kept.peek().hash) {
            keptItems.remove(kept.poll().key);
            kept.add(entry);
            keptItems.put(key, item);
        }
        return true;
    }

    /** The distinct localities offered. */
    public int distinct() {
        return seen.size();
    }

    /** True when there were more localities than the sample holds. */
    public boolean isCapped() {
        return seen.size() > max;
    }

    /** The kept items, in the order they were offered. */
    public List<T> items() {
        ArrayList<Entry<T>> entries = new ArrayList<>(kept);
        entries.sort(Comparator.comparingInt(e -> e.order));
        ArrayList<T> items = new ArrayList<>(entries.size());
        for (Entry<T> e : entries) items.add(e.item);
        return items;
    }

    /** A well-mixed number from the coordinates (the splitmix64 finalizer): neighbours get unrelated values. */
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
}

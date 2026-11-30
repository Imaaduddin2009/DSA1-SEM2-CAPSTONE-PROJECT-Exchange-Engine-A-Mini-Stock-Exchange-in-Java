package core;

import java.util.Comparator;

/**
 * What a heap actually stores: the immutable facts that decide priority.
 * Quantity lives in HeapBook's id-indexed array, so fills can shrink it without moving the entry.
 * The sequence is the arrival number, used only to break a price tie in favour of the earliest order.
 */
public final class HeapEntry {
    private final int id;
    private final long price;
    private final long sequence;

    public HeapEntry(int id, long price, long sequence) {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive: " + id);
        }
        if (price <= 0) {
            throw new IllegalArgumentException("price must be positive: " + price);
        }
        if (sequence < 1) {
            throw new IllegalArgumentException("sequence must be positive: " + sequence);
        }
        this.id = id;
        this.price = price;
        this.sequence = sequence;
    }

    public int id() {
        return id;
    }

    public long price() {
        return price;
    }

    public long sequence() {
        return sequence;
    }

    /**
     * Bid priority: higher price wins; on a tie the smaller arrival sequence wins.
     * Negative means "a belongs nearer the top of the heap than b", which is all the heap needs.
     */
    public static Comparator<HeapEntry> bidsFirst() {
        return new Comparator<HeapEntry>() {
            @Override
            public int compare(HeapEntry a, HeapEntry b) {
                if (a.price != b.price) {
                    return Long.compare(b.price, a.price);
                }
                return Long.compare(a.sequence, b.sequence);
            }
        };
    }

    /** Ask priority: lower price wins; on a tie the smaller arrival sequence wins. */
    public static Comparator<HeapEntry> asksFirst() {
        return new Comparator<HeapEntry>() {
            @Override
            public int compare(HeapEntry a, HeapEntry b) {
                if (a.price != b.price) {
                    return Long.compare(a.price, b.price);
                }
                return Long.compare(a.sequence, b.sequence);
            }
        };
    }

    @Override
    public String toString() {
        return "#" + id + "@" + price + "/seq" + sequence;
    }
}

package core;

import java.util.Comparator;
import java.util.PriorityQueue;

/**
 * The same order-queue contract backed by java.util.PriorityQueue and the same comparator.
 * add/poll are O(log n) and peek is O(1), exactly like the hand-written heap.
 * Correct because PriorityQueue keeps its head equal to the comparator's best element; only
 * comparisons can be observed, so swaps() stays 0 (its internal moves are hidden from us).
 */
public final class JavaOrderQueue implements OrderQueue {
    private final PriorityQueue<HeapEntry> queue;
    private long comparisons;

    public JavaOrderQueue(final Comparator<HeapEntry> delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("comparator is required");
        }
        Comparator<HeapEntry> counting = new Comparator<HeapEntry>() {
            @Override
            public int compare(HeapEntry a, HeapEntry b) {
                comparisons++;
                return delegate.compare(a, b);
            }
        };
        this.queue = new PriorityQueue<>(counting);
    }

    @Override
    public void add(HeapEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("entry is required");
        }
        queue.add(entry);
    }

    @Override
    public HeapEntry peek() {
        return queue.peek();
    }

    @Override
    public HeapEntry poll() {
        return queue.poll();
    }

    @Override
    public int size() {
        return queue.size();
    }

    @Override
    public boolean isEmpty() {
        return queue.isEmpty();
    }

    @Override
    public long comparisons() {
        return comparisons;
    }

    /** java.util.PriorityQueue does not expose its internal element moves. */
    @Override
    public long swaps() {
        return 0;
    }

    @Override
    public void resetCounters() {
        comparisons = 0;
    }
}

package core;

/**
 * A priority queue of heap entries where "best" is defined by the comparator given at construction.
 * Implementations: ArrayOrderHeap (our own binary heap) and JavaOrderQueue (java.util.PriorityQueue).
 * peek returns null on an empty queue, so callers do not have to catch an exception.
 */
public interface OrderQueue {
    void add(HeapEntry entry);

    HeapEntry peek();

    HeapEntry poll();

    int size();

    boolean isEmpty();

    /** Comparator calls made by this queue since the last reset. */
    long comparisons();

    /** Element-to-element swaps performed by this queue since the last reset. */
    long swaps();

    void resetCounters();
}

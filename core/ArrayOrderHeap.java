package core;

import java.util.Comparator;

/**
 * Our own binary heap in a plain array of HeapEntry, ordered by a caller-supplied comparator.
 * add and poll are O(log n), peek is O(1); the backing array doubles, so n inserts cost O(n log n).
 * Correct because sift-up and sift-down restore the heap rule after every change, keeping the
 * comparator's best entry at index 0; equal entries are ordered by the comparator's tie-break.
 */
public final class ArrayOrderHeap implements OrderQueue {
    private static final int INITIAL_CAPACITY = 16;

    private final Comparator<HeapEntry> comparator;
    private HeapEntry[] items;
    private int size;
    private long comparisons;
    private long swaps;

    public ArrayOrderHeap(Comparator<HeapEntry> comparator) {
        if (comparator == null) {
            throw new IllegalArgumentException("comparator is required");
        }
        this.comparator = comparator;
        this.items = new HeapEntry[INITIAL_CAPACITY];
    }

    @Override
    public void add(HeapEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("entry is required");
        }
        if (size == items.length) {
            grow();
        }
        items[size] = entry;
        size++;
        siftUp(size - 1);
    }

    @Override
    public HeapEntry peek() {
        return size == 0 ? null : items[0];
    }

    @Override
    public HeapEntry poll() {
        if (size == 0) {
            return null;
        }
        HeapEntry best = items[0];
        size--;
        items[0] = items[size];
        items[size] = null; // drop the stale reference
        if (size > 0) {
            siftDown(0);
        }
        return best;
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return size == 0;
    }

    @Override
    public long comparisons() {
        return comparisons;
    }

    @Override
    public long swaps() {
        return swaps;
    }

    @Override
    public void resetCounters() {
        comparisons = 0;
        swaps = 0;
    }

    /** Walks a new entry up until its parent is at least as good; at most log2(n) levels. */
    private void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            comparisons++;
            if (comparator.compare(items[index], items[parent]) >= 0) {
                break;
            }
            swap(index, parent);
            index = parent;
        }
    }

    /** Walks a displaced root down, always trading places with the better child. */
    private void siftDown(int index) {
        while (true) {
            int left = 2 * index + 1;
            int right = left + 1;
            int best = index;

            if (left < size) {
                comparisons++;
                if (comparator.compare(items[left], items[best]) < 0) {
                    best = left;
                }
            }
            if (right < size) {
                comparisons++;
                if (comparator.compare(items[right], items[best]) < 0) {
                    best = right;
                }
            }
            if (best == index) {
                return;
            }
            swap(index, best);
            index = best;
        }
    }

    private void swap(int a, int b) {
        HeapEntry temporary = items[a];
        items[a] = items[b];
        items[b] = temporary;
        swaps++;
    }

    private void grow() {
        HeapEntry[] bigger = new HeapEntry[items.length * 2];
        System.arraycopy(items, 0, bigger, 0, size);
        items = bigger;
    }
}

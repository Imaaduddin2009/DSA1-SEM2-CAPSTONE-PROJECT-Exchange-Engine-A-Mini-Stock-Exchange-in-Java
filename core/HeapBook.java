package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Fast exchange engine: a max-heap of bids, a min-heap of asks, both ordered by price then arrival.
 * Each fill is O(log n) for the heap removal (a partial fill is O(1)); cancel is O(1) because it only
 * marks an id, and the O(log n) cleanup is paid later when that stale entry reaches the top.
 * Correct because the heap top is exactly the price-time best order, so matching it repeatedly
 * produces the same trades as BaselineBook's full scan.
 */
public final class HeapBook implements Book {
    /** Which priority queue implementation to use; the matching rules are identical. */
    public enum Backend {
        ARRAY_HEAP,
        JAVA_PRIORITY_QUEUE
    }

    private static final int INITIAL_IDS = 16;

    private final OrderQueue bids;
    private final OrderQueue asks;

    // Quantity and cancellation live in arrays indexed by order id, not inside the heap entries.
    // This is what makes a partial fill and a lazy cancel cheap: no heap entry has to move.
    private long[] remaining;
    private boolean[] cancelled;

    private long nextSequence = 1;
    private long rejectedOrders;
    private long discardedMarketUnits;

    public HeapBook() {
        this(Backend.ARRAY_HEAP);
    }

    public HeapBook(Backend backend) {
        if (backend == null) {
            throw new IllegalArgumentException("backend is required");
        }
        this.bids = create(backend, HeapEntry.bidsFirst());
        this.asks = create(backend, HeapEntry.asksFirst());
        this.remaining = new long[INITIAL_IDS];
        this.cancelled = new boolean[INITIAL_IDS];
    }

    @Override
    public List<Trade> submitLimit(int id, Side side, long price, long qty) {
        if (id <= 0 || side == null || price <= 0 || qty <= 0) {
            rejectedOrders++;
            return Collections.emptyList();
        }
        long sequence = nextSequence++;
        return match(id, side, OrderType.LIMIT, price, qty, sequence);
    }

    @Override
    public List<Trade> submitMarket(int id, Side side, long qty) {
        if (id <= 0 || side == null || qty <= 0) {
            rejectedOrders++;
            return Collections.emptyList();
        }
        long sequence = nextSequence++;
        return match(id, side, OrderType.MARKET, 0L, qty, sequence);
    }

    /**
     * Lazy cancellation: mark the id and drop its quantity to zero; leave the heap entry alone.
     * That is O(1). The entry is discarded by peekLive the next time it reaches the top, where the
     * O(log n) removal would have had to happen anyway.
     */
    @Override
    public void cancel(int id) {
        if (id <= 0 || id >= remaining.length) {
            return;
        }
        if (remaining[id] <= 0) {
            return; // unknown, already filled, or already cancelled
        }
        cancelled[id] = true;
        remaining[id] = 0;
    }

    @Override
    public long bestBid() {
        HeapEntry top = peekLive(bids);
        return top == null ? -1 : top.price();
    }

    @Override
    public long bestAsk() {
        HeapEntry top = peekLive(asks);
        return top == null ? -1 : top.price();
    }

    @Override
    public long remainingOf(int id) {
        if (id <= 0 || id >= remaining.length) {
            return 0;
        }
        return remaining[id];
    }

    public boolean isCancelled(int id) {
        return id > 0 && id < cancelled.length && cancelled[id];
    }

    /** Entries physically stored in the bid heap, including cancelled entries awaiting cleanup. */
    public int storedBidEntries() {
        return bids.size();
    }

    /** Entries physically stored in the ask heap, including cancelled entries awaiting cleanup. */
    public int storedAskEntries() {
        return asks.size();
    }

    public long comparisons() {
        return bids.comparisons() + asks.comparisons();
    }

    public long swaps() {
        return bids.swaps() + asks.swaps();
    }

    /** Comparisons plus swaps: one number for the doubling table. */
    public long operations() {
        return comparisons() + swaps();
    }

    public long rejectedOrders() {
        return rejectedOrders;
    }

    public long discardedMarketUnits() {
        return discardedMarketUnits;
    }

    /** Clears measurement counters; ids and arrival sequence are untouched. */
    public void resetCounters() {
        bids.resetCounters();
        asks.resetCounters();
        rejectedOrders = 0;
        discardedMarketUnits = 0;
    }

    private List<Trade> match(int id, Side side, OrderType type, long price,
            long quantity, long sequence) {
        List<Trade> trades = new ArrayList<>();
        OrderQueue opposite = side == Side.BUY ? asks : bids;
        long left = quantity;

        while (left > 0) {
            HeapEntry best = peekLive(opposite);
            if (best == null) {
                break;
            }
            if (type == OrderType.LIMIT
                    && (side == Side.BUY ? best.price() > price : best.price() < price)) {
                break;
            }

            long available = remaining[best.id()];
            long qty = Math.min(left, available);
            remaining[best.id()] -= qty;
            left -= qty;

            // Rule 5: the trade happens at the resting order's price.
            int buyId = side == Side.BUY ? id : best.id();
            int sellId = side == Side.BUY ? best.id() : id;
            trades.add(new Trade(buyId, sellId, best.price(), qty));

            if (remaining[best.id()] == 0) {
                opposite.poll(); // only now does the entry leave the heap
            }
        }

        if (type == OrderType.LIMIT) {
            if (left > 0) {
                ensureIdCapacity(id);
                remaining[id] = left;
                cancelled[id] = false;
                (side == Side.BUY ? bids : asks).add(new HeapEntry(id, price, sequence));
            }
        } else {
            // Rule 4: whatever a market order cannot fill is discarded, never rested.
            discardedMarketUnits += left;
        }
        return trades;
    }

    /**
     * Returns the first live top entry. Stale entries (cancelled or fully filled) are polled away,
     * so a best-price read is O(1) when the top is clean and O(log n) per stale entry otherwise.
     * Correct because every discarded entry has quantity zero and can never trade again.
     */
    private HeapEntry peekLive(OrderQueue queue) {
        while (!queue.isEmpty()) {
            HeapEntry top = queue.peek();
            if (cancelled[top.id()] || remaining[top.id()] == 0) {
                queue.poll();
            } else {
                return top;
            }
        }
        return null;
    }

    private void ensureIdCapacity(int id) {
        if (id < remaining.length) {
            return;
        }
        int newLength = Math.max(id + 1, remaining.length * 2);
        long[] biggerRemaining = new long[newLength];
        boolean[] biggerCancelled = new boolean[newLength];
        System.arraycopy(remaining, 0, biggerRemaining, 0, remaining.length);
        System.arraycopy(cancelled, 0, biggerCancelled, 0, cancelled.length);
        remaining = biggerRemaining;
        cancelled = biggerCancelled;
    }

    private static OrderQueue create(Backend backend, Comparator<HeapEntry> comparator) {
        if (backend == Backend.JAVA_PRIORITY_QUEUE) {
            return new JavaOrderQueue(comparator);
        }
        return new ArrayOrderHeap(comparator);
    }
}

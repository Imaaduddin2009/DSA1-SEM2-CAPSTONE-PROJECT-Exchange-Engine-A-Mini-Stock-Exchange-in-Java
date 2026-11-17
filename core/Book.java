package core;

import java.util.List;

/**
 * The common surface of every engine: submit, cancel, inspect the best prices.
 * Having one interface lets tests replay the same script against BaselineBook and HeapBook.
 * remainingOf is inspection only; it never changes the book or the operation counters.
 */
public interface Book {
    List<Trade> submitLimit(int id, Side side, long price, long qty);

    List<Trade> submitMarket(int id, Side side, long qty);

    void cancel(int id);

    long bestBid();

    long bestAsk();

    /** Units still waiting on this order, or 0 when it is not in the book. */
    long remainingOf(int id);
}

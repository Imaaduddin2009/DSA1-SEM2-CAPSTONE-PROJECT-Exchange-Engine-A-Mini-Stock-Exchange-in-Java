package core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Slow, obviously correct exchange engine.
 *
 * Best-price search: linear scan over every waiting order on one side, remembering the
 * best price and, on a price tie, the smallest arrival sequence. O(n) per scan.
 * Correct because every order is inspected, so the winner really is the extreme price,
 * and the sequence test guarantees the earliest order among equals.
 *
 * Matching: each fill repeats that scan, so a sweep of k fills costs O(n*k); cancel is O(n).
 * Because each trade takes from the current best order, no better price is ever skipped.
 */
public final class BaselineBook implements Book {
    private final OrderArray bids = new OrderArray();
    private final OrderArray asks = new OrderArray();

    private long nextSequence = 1;
    private long examined;
    private long rejectedOrders;
    private long discardedMarketUnits;

    public List<Trade> submitLimit(int id, Side side, long price, long qty) {
        if (id <= 0 || side == null || price <= 0 || qty <= 0) {
            rejectedOrders++;
            return Collections.emptyList();
        }
        Order order = new Order(id, side, OrderType.LIMIT, price, qty, nextSequence++);
        return match(order);
    }

    public List<Trade> submitMarket(int id, Side side, long qty) {
        if (id <= 0 || side == null || qty <= 0) {
            rejectedOrders++;
            return Collections.emptyList();
        }
        Order order = new Order(id, side, OrderType.MARKET, 0L, qty, nextSequence++);
        return match(order);
    }

    /** Removes the rest of a waiting order; unknown or fully filled ids are a harmless no-op. */
    public void cancel(int id) {
        if (id <= 0) {
            return;
        }
        if (removeById(bids, id)) {
            return;
        }
        removeById(asks, id);
    }

    /** Highest bid price, or -1 when there are no bids. Counts as a search. */
    public long bestBid() {
        if (bids.isEmpty()) {
            return -1;
        }
        return bids.get(bestIndex(bids, true)).price();
    }

    /** Lowest ask price, or -1 when there are no asks. Counts as a search. */
    public long bestAsk() {
        if (asks.isEmpty()) {
            return -1;
        }
        return asks.get(bestIndex(asks, false)).price();
    }

    public int bidCount() {
        return bids.size();
    }

    public int askCount() {
        return asks.size();
    }

    /**
     * Test-friendly view of a resting order, or null if it is not in the book.
     * Deliberately does not touch the operation counter; this is inspection, not matching.
     */
    public Order restingOrder(int id) {
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i).id() == id) {
                return bids.get(i);
            }
        }
        for (int i = 0; i < asks.size(); i++) {
            if (asks.get(i).id() == id) {
                return asks.get(i);
            }
        }
        return null;
    }

    /** Units left on a waiting order, or 0 when it is not in the book. Inspection only. */
    @Override
    public long remainingOf(int id) {
        Order order = restingOrder(id);
        return order == null ? 0 : order.remaining();
    }

    /** Every waiting order looked at by a best-price scan or a cancel lookup. */
    public long examined() {
        return examined;
    }

    public long rejectedOrders() {
        return rejectedOrders;
    }

    /** Units of market orders that found no counterparty and were thrown away. */
    public long discardedMarketUnits() {
        return discardedMarketUnits;
    }

    /** Clears measurement counters; order ids and arrival sequence are untouched. */
    public void resetCounters() {
        examined = 0;
        rejectedOrders = 0;
        discardedMarketUnits = 0;
    }

    private List<Trade> match(Order incoming) {
        List<Trade> trades = new ArrayList<>();
        OrderArray opposite = incoming.side() == Side.BUY ? asks : bids;

        while (incoming.remaining() > 0 && !opposite.isEmpty()) {
            int index = bestIndex(opposite, incoming.side() == Side.SELL);
            Order resting = opposite.get(index);

            if (incoming.isLimit() && !crosses(incoming, resting)) {
                break;
            }

            long qty = Math.min(incoming.remaining(), resting.remaining());
            incoming.fill(qty);
            resting.fill(qty);

            // Rule 5: the trade happens at the resting order's price.
            int buyId = incoming.side() == Side.BUY ? incoming.id() : resting.id();
            int sellId = incoming.side() == Side.BUY ? resting.id() : incoming.id();
            trades.add(new Trade(buyId, sellId, resting.price(), qty));

            if (resting.isFilled()) {
                opposite.removeAt(index);
            }
        }

        if (incoming.isLimit()) {
            if (incoming.remaining() > 0) {
                (incoming.side() == Side.BUY ? bids : asks).add(incoming);
            }
        } else {
            // Rule 4: whatever a market order cannot fill is discarded, never rested.
            discardedMarketUnits += incoming.remaining();
        }
        return trades;
    }

    private boolean crosses(Order incoming, Order resting) {
        if (incoming.side() == Side.BUY) {
            return resting.price() <= incoming.price();
        }
        return resting.price() >= incoming.price();
    }

    /**
     * Linear best-price search: O(n) time, O(1) extra space.
     * Correct because all orders are examined and ties go to the smaller arrival sequence.
     */
    private int bestIndex(OrderArray book, boolean highestWins) {
        int bestIndex = -1;
        long bestPrice = 0;
        long bestSequence = 0;
        for (int i = 0; i < book.size(); i++) {
            examined++;
            Order candidate = book.get(i);
            boolean better;
            if (bestIndex < 0) {
                better = true;
            } else if (candidate.price() != bestPrice) {
                better = highestWins ? candidate.price() > bestPrice : candidate.price() < bestPrice;
            } else {
                better = candidate.sequence() < bestSequence;
            }
            if (better) {
                bestIndex = i;
                bestPrice = candidate.price();
                bestSequence = candidate.sequence();
            }
        }
        return bestIndex;
    }

    private boolean removeById(OrderArray book, int id) {
        for (int i = 0; i < book.size(); i++) {
            examined++;
            if (book.get(i).id() == id) {
                book.removeAt(i);
                return true;
            }
        }
        return false;
    }
}

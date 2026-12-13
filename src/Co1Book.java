import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

final class Co1Book {
    private final ArrayList<Order> bids = new ArrayList<Order>();
    private final ArrayList<Order> asks = new ArrayList<Order>();
    private long sequence;
    private int rejectedOrders;
    private long discardedUnits;

    ArrayList<Trade> submitLimit(int id, boolean buy, long price, long quantity) {
        if (price <= 0 || quantity <= 0) {
            rejectedOrders++;
            return new ArrayList<Trade>();
        }
        return match(id, buy, price, quantity, price, false);
    }

    ArrayList<Trade> submitMarket(int id, boolean buy, long quantity) {
        if (quantity <= 0) {
            rejectedOrders++;
            return new ArrayList<Trade>();
        }
        long limit = buy ? Long.MAX_VALUE : 0L;
        return match(id, buy, limit, quantity, 0L, true);
    }

    private ArrayList<Trade> match(int id, boolean buy, long limit, long quantity,
            long restingPrice, boolean market) {
        ArrayList<Trade> trades = new ArrayList<Trade>();
        long left = quantity;
        ArrayList<Order> makers = buy ? asks : bids;

        while (left > 0) {
            int best = bestIndex(makers, buy);
            if (best < 0) {
                break;
            }
            Order maker = makers.get(best);
            if (buy ? maker.price() > limit : maker.price() < limit) {
                break;
            }
            long fill = Math.min(left, maker.remaining());
            int buyId = buy ? id : maker.id();
            int sellId = buy ? maker.id() : id;
            trades.add(new Trade(buyId, sellId, maker.price(), fill));
            maker.fill(fill);
            left -= fill;
            if (maker.remaining() == 0) {
                makers.remove(best);
            }
        }

        if (left > 0) {
            if (market) {
                discardedUnits += left;
            } else {
                ArrayList<Order> resting = buy ? bids : asks;
                resting.add(new Order(id, buy, restingPrice, left, sequence++));
            }
        }
        return trades;
    }

    private int bestIndex(ArrayList<Order> orders, boolean wantLowest) {
        int best = -1;
        for (int i = 0; i < orders.size(); i++) {
            if (best < 0) {
                best = i;
                continue;
            }
            Order current = orders.get(i);
            Order winner = orders.get(best);
            boolean better;
            if (current.price() != winner.price()) {
                better = wantLowest ? current.price() < winner.price()
                                    : current.price() > winner.price();
            } else {
                better = current.sequence() < winner.sequence();
            }
            if (better) {
                best = i;
            }
        }
        return best;
    }

    long bestBid() {
        return priceAt(bids, false);
    }

    long bestAsk() {
        return priceAt(asks, true);
    }

    private long priceAt(ArrayList<Order> orders, boolean wantLowest) {
        int index = bestIndex(orders, wantLowest);
        return index < 0 ? -1L : orders.get(index).price();
    }

    long remaining(int id) {
        for (int i = 0; i < bids.size(); i++) {
            if (bids.get(i).id() == id) {
                return bids.get(i).remaining();
            }
        }
        for (int i = 0; i < asks.size(); i++) {
            if (asks.get(i).id() == id) {
                return asks.get(i).remaining();
            }
        }
        return -1L;
    }

    boolean cancel(int id) {
        for (int i = bids.size() - 1; i >= 0; i--) {
            if (bids.get(i).id() == id) {
                bids.remove(i);
                return true;
            }
        }
        for (int i = asks.size() - 1; i >= 0; i--) {
            if (asks.get(i).id() == id) {
                asks.remove(i);
                return true;
            }
        }
        return false;
    }

    long totalRemaining(boolean buy) {
        ArrayList<Order> side = buy ? bids : asks;
        return sumRemaining(side, 0);
    }

    // Recursion on an ArrayList: base case is index == size; recursive case adds
    // this order's remaining quantity and solves the smaller sub-problem at index + 1.
    private long sumRemaining(ArrayList<Order> orders, int index) {
        if (index == orders.size()) {
            return 0L;
        }
        return orders.get(index).remaining() + sumRemaining(orders, index + 1);
    }

    int countOrders(boolean buy) {
        ArrayList<Order> side = buy ? bids : asks;
        return countRecursive(side, 0);
    }

    // Recursive traversal/count: same structure as sumRemaining, showing recursion as a way to walk a list.
    private int countRecursive(ArrayList<Order> orders, int index) {
        if (index == orders.size()) {
            return 0;
        }
        return 1 + countRecursive(orders, index + 1);
    }

    // Prefix sums: build one cumulative array, then answer any range in O(1).
    long[] depthPrefix(boolean buy) {
        Order[] orders = snapshot(buy);
        long[] prefix = new long[orders.length + 1];
        for (int i = 0; i < orders.length; i++) {
            prefix[i + 1] = prefix[i] + orders[i].remaining();
        }
        return prefix;
    }

    // Range is [from, to): prefix[to] - prefix[from].
    long depthRange(long[] prefix, int from, int to) {
        if (from < 0 || to < from || to >= prefix.length) {
            return -1L;
        }
        return prefix[to] - prefix[from];
    }

    // Brute-force baseline for the same query: sum the range directly.
    long depthRangeBrute(boolean buy, int from, int to) {
        Order[] orders = snapshot(buy);
        if (from < 0 || to < from || to > orders.length) {
            return -1L;
        }
        long total = 0L;
        for (int i = from; i < to; i++) {
            total += orders[i].remaining();
        }
        return total;
    }

    // Fixed sliding window: largest total quantity in any k consecutive orders.
    long maxQuantityWindow(boolean buy, int k) {
        Order[] orders = snapshot(buy);
        if (k <= 0 || k > orders.length) {
            return 0L;
        }
        long sum = 0L;
        for (int i = 0; i < k; i++) {
            sum += orders[i].remaining();
        }
        long best = sum;
        for (int i = k; i < orders.length; i++) {
            sum += orders[i].remaining() - orders[i - k].remaining();
            if (sum > best) {
                best = sum;
            }
        }
        return best;
    }

    // Two-pointer merge: bids are highest-first, asks are lowest-first.
    // Walk bids from the front and asks from the back to produce one high-to-low ladder.
    long[] mergedPrices() {
        Order[] bidOrders = snapshot(true);
        Order[] askOrders = snapshot(false);
        long[] merged = new long[bidOrders.length + askOrders.length];
        int bid = 0;
        int ask = askOrders.length - 1;
        int out = 0;
        while (bid < bidOrders.length || ask >= 0) {
            if (ask < 0 || (bid < bidOrders.length
                    && bidOrders[bid].price() >= askOrders[ask].price())) {
                merged[out++] = bidOrders[bid++].price();
            } else {
                merged[out++] = askOrders[ask--].price();
            }
        }
        return merged;
    }

    Order[] snapshot(boolean buy) {
        Order[] result = (buy ? bids : asks).toArray(new Order[0]);
        Arrays.sort(result, new Comparator<Order>() {
            @Override
            public int compare(Order left, Order right) {
                if (left.price() != right.price()) {
                    return buy ? Long.compare(right.price(), left.price())
                               : Long.compare(left.price(), right.price());
                }
                return Long.compare(left.sequence(), right.sequence());
            }
        });
        return result;
    }

    int rejectedOrders() {
        return rejectedOrders;
    }

    long discardedUnits() {
        return discardedUnits;
    }
}

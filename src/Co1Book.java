import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

final class Co1Book {
    private final ArrayList<Order> bids = new ArrayList<Order>();
    private final ArrayList<Order> asks = new ArrayList<Order>();
    private final TradeQueue tradeLog = new TradeQueue();
    private final ActionStack restingStack = new ActionStack();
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
            Trade trade = new Trade(buyId, sellId, maker.price(), fill);
            trades.add(trade);
            tradeLog.enqueue(trade);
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
                restingStack.push(id);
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

    int undoLastResting() {
        while (!restingStack.isEmpty()) {
            int id = restingStack.pop();
            if (cancel(id)) {
                return id;
            }
        }
        return -1;
    }

    TradeQueue tradeLog() {
        return tradeLog;
    }

    ActionStack restingStack() {
        return restingStack;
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

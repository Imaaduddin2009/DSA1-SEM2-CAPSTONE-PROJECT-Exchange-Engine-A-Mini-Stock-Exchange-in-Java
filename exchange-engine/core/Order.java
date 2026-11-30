package core;

/**
 * One order inside the exchange.
 * Identity fields never change; only {@link #remaining} shrinks as trades happen.
 */
public final class Order {
    private final int id;
    private final Side side;
    private final OrderType type;
    private final long price;
    private final long quantity;
    private final long sequence;
    private long remaining;

    /**
     * @param id       positive, unique, increasing per the specification
     * @param price    positive for LIMIT orders; exactly 0 for MARKET orders
     * @param sequence arrival number used only to break price ties (smaller = earlier)
     */
    public Order(int id, Side side, OrderType type, long price, long quantity, long sequence) {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive: " + id);
        }
        if (side == null) {
            throw new IllegalArgumentException("side is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
        if (type == OrderType.LIMIT && price <= 0) {
            throw new IllegalArgumentException("limit price must be positive: " + price);
        }
        if (type == OrderType.MARKET && price != 0) {
            throw new IllegalArgumentException("market order has no price: " + price);
        }
        if (sequence < 0) {
            throw new IllegalArgumentException("sequence must not be negative: " + sequence);
        }
        this.id = id;
        this.side = side;
        this.type = type;
        this.price = price;
        this.quantity = quantity;
        this.sequence = sequence;
        this.remaining = quantity;
    }

    public int id() {
        return id;
    }

    public Side side() {
        return side;
    }

    public OrderType type() {
        return type;
    }

    public long price() {
        return price;
    }

    public long quantity() {
        return quantity;
    }

    public long sequence() {
        return sequence;
    }

    public long remaining() {
        return remaining;
    }

    public boolean isFilled() {
        return remaining == 0;
    }

    public boolean isLimit() {
        return type == OrderType.LIMIT;
    }

    public boolean isMarket() {
        return type == OrderType.MARKET;
    }

    /**
     * Takes up to {@code units} from this order.
     *
     * @return the number of units actually taken (never more than {@link #remaining()})
     */
    public long fill(long units) {
        if (units <= 0) {
            return 0;
        }
        long taken = Math.min(units, remaining);
        remaining -= taken;
        return taken;
    }

    /** Removes whatever is left of this order and returns how much was removed. */
    public long cancelRemaining() {
        long removed = remaining;
        remaining = 0;
        return removed;
    }

    @Override
    public String toString() {
        String where = isLimit() ? "@" + price : "@market";
        return "Order#" + id + " " + side + " " + type + " " + where
                + " x" + quantity + " (remaining " + remaining + ")";
    }
}

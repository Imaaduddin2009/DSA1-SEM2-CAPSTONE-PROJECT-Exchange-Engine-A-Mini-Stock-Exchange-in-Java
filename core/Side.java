package core;

/** The two sides of the order book: a BUY order is a bid, a SELL order is an ask. */
public enum Side {
    BUY,
    SELL;

    /** Returns the other side; useful when an incoming order matches against the opposite book. */
    public Side opposite() {
        return this == BUY ? SELL : BUY;
    }
}

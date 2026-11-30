final class Order {
    private final int id;
    private final boolean buy;
    private final long price;
    private final long sequence;
    private long remaining;

    Order(int id, boolean buy, long price, long quantity, long sequence) {
        this.id = id;
        this.buy = buy;
        this.price = price;
        this.remaining = quantity;
        this.sequence = sequence;
    }

    int id() {
        return id;
    }

    boolean isBuy() {
        return buy;
    }

    long price() {
        return price;
    }

    long remaining() {
        return remaining;
    }

    long sequence() {
        return sequence;
    }

    void fill(long quantity) {
        remaining -= quantity;
    }
}

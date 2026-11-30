final class Trade {
    private final int buyId;
    private final int sellId;
    private final long price;
    private final long quantity;

    Trade(int buyId, int sellId, long price, long quantity) {
        this.buyId = buyId;
        this.sellId = sellId;
        this.price = price;
        this.quantity = quantity;
    }

    int buyId() {
        return buyId;
    }

    int sellId() {
        return sellId;
    }

    long price() {
        return price;
    }

    long quantity() {
        return quantity;
    }

    @Override
    public String toString() {
        return "order " + buyId + " bought " + quantity + " @ " + price
                + " from order " + sellId;
    }
}

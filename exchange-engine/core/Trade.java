package core;

/**
 * A completed match between one buy order and one sell order.
 * Prices and quantities are long because price * quantity can overflow int.
 */
public final class Trade {
    private final int buyId;
    private final int sellId;
    private final long price;
    private final long quantity;

    public Trade(int buyId, int sellId, long price, long quantity) {
        if (buyId <= 0 || sellId <= 0) {
            throw new IllegalArgumentException("trade ids must be positive: " + buyId + "/" + sellId);
        }
        if (price <= 0) {
            throw new IllegalArgumentException("trade price must be positive: " + price);
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("trade quantity must be positive: " + quantity);
        }
        this.buyId = buyId;
        this.sellId = sellId;
        this.price = price;
        this.quantity = quantity;
    }

    public int buyId() {
        return buyId;
    }

    public int sellId() {
        return sellId;
    }

    public long price() {
        return price;
    }

    public long quantity() {
        return quantity;
    }

    /** Total cash traded: price * quantity, always computed in long. */
    public long value() {
        return Math.multiplyExact(price, quantity);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Trade)) {
            return false;
        }
        Trade that = (Trade) other;
        return buyId == that.buyId
                && sellId == that.sellId
                && price == that.price
                && quantity == that.quantity;
    }

    @Override
    public int hashCode() {
        int result = buyId;
        result = 31 * result + sellId;
        result = 31 * result + (int) (price ^ (price >>> 32));
        result = 31 * result + (int) (quantity ^ (quantity >>> 32));
        return result;
    }

    /** Written in the project's hand-worked notation: (buyId, sellId, price, qty). */
    @Override
    public String toString() {
        return "(" + buyId + "," + sellId + "," + price + "," + quantity + ")";
    }
}

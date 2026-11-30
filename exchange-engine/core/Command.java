package core;

/**
 * One scripted instruction for the engine, so a test can replay a scenario.
 * This is the extra class beyond the brief: LIMIT/MARKET instructions carry an
 * order id, while a CANCEL carries only the id it wants removed.
 */
public final class Command {
    public enum Kind {
        LIMIT,
        MARKET,
        CANCEL
    }

    private final Kind kind;
    private final int orderId;
    private final Side side;
    private final long price;
    private final long quantity;
    private final int targetId;

    private Command(Kind kind, int orderId, Side side, long price, long quantity, int targetId) {
        this.kind = kind;
        this.orderId = orderId;
        this.side = side;
        this.price = price;
        this.quantity = quantity;
        this.targetId = targetId;
    }

    public static Command limit(int orderId, Side side, long price, long quantity) {
        if (price <= 0 || quantity <= 0) {
            throw new IllegalArgumentException("limit needs price > 0 and quantity > 0");
        }
        return new Command(Kind.LIMIT, orderId, side, price, quantity, 0);
    }

    public static Command market(int orderId, Side side, long quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("market needs quantity > 0");
        }
        return new Command(Kind.MARKET, orderId, side, 0, quantity, 0);
    }

    public static Command cancel(int targetId) {
        if (targetId <= 0) {
            throw new IllegalArgumentException("cancel needs a positive target id");
        }
        return new Command(Kind.CANCEL, 0, null, 0, 0, targetId);
    }

    public Kind kind() {
        return kind;
    }

    /** Id of the new order; 0 for a CANCEL. */
    public int orderId() {
        return orderId;
    }

    /** Side of the new order; null for a CANCEL. */
    public Side side() {
        return side;
    }

    /** Limit price; 0 for MARKET and CANCEL. */
    public long price() {
        return price;
    }

    /** Quantity; 0 for CANCEL. */
    public long quantity() {
        return quantity;
    }

    /** Id to remove; 0 unless this is a CANCEL. */
    public int targetId() {
        return targetId;
    }

    @Override
    public String toString() {
        if (kind == Kind.CANCEL) {
            return "CANCEL " + targetId;
        }
        if (kind == Kind.LIMIT) {
            return "LIMIT " + orderId + " " + side + " " + price + " x" + quantity;
        }
        return "MARKET " + orderId + " " + side + " x" + quantity;
    }
}

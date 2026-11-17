package core;

/**
 * Growable array of orders, the "plain arrays" workhorse behind the baseline book.
 * add is O(1) amortised (capacity doubles); removeAt is O(n) because later elements shift left.
 * Correct because size always equals the number of stored orders and slots [0, size) are contiguous.
 */
public final class OrderArray {
    private static final int INITIAL_CAPACITY = 8;

    private Order[] items;
    private int size;

    public OrderArray() {
        this.items = new Order[INITIAL_CAPACITY];
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public Order get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("index " + index + " outside [0, " + size + ")");
        }
        return items[index];
    }

    public void add(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("order is required");
        }
        if (size == items.length) {
            grow();
        }
        items[size] = order;
        size++;
    }

    /** Removes and returns the order at {@code index}, shifting the tail left to keep order. */
    public Order removeAt(int index) {
        Order removed = get(index);
        for (int i = index; i < size - 1; i++) {
            items[i] = items[i + 1];
        }
        size--;
        items[size] = null; // drop the stale reference
        return removed;
    }

    private void grow() {
        Order[] bigger = new Order[items.length * 2];
        for (int i = 0; i < size; i++) {
            bigger[i] = items[i];
        }
        items = bigger;
    }
}

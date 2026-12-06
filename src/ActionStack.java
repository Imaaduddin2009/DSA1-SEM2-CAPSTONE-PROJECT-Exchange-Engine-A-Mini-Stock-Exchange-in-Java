final class ActionStack {
    private int[] items = new int[4];
    private int top;

    void push(int orderId) {
        if (top == items.length) {
            int[] bigger = new int[items.length * 2];
            for (int i = 0; i < items.length; i++) {
                bigger[i] = items[i];
            }
            items = bigger;
        }
        items[top++] = orderId;
    }

    int pop() {
        if (top == 0) {
            return -1;
        }
        return items[--top];
    }

    int peek() {
        return top == 0 ? -1 : items[top - 1];
    }

    boolean isEmpty() {
        return top == 0;
    }

    int size() {
        return top;
    }
}

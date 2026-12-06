final class TradeQueue {
    private TradeNode head;
    private TradeNode tail;
    private int size;

    void enqueue(Trade trade) {
        TradeNode node = new TradeNode(trade);
        if (tail == null) {
            head = node;
            tail = node;
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    Trade dequeue() {
        if (head == null) {
            return null;
        }
        Trade value = head.value;
        head = head.next;
        if (head == null) {
            tail = null;
        }
        size--;
        return value;
    }

    Trade peek() {
        return head == null ? null : head.value;
    }

    boolean isEmpty() {
        return head == null;
    }

    int size() {
        return size;
    }
}

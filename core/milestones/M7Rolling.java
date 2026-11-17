package core.milestones;

/**
 * Milestone 7: rolling maximum and minimum over the last k trade prices.
 * A window is complete only after k prices have arrived, so k greater than the number
 * of prices produces no answers.
 */
public final class M7Rolling {
    private M7Rolling() {
    }

    /** Both rolling series plus the operation count that produced them. */
    public static final class Result {
        private final long[] maxima;
        private final long[] minima;
        private final long operations;

        Result(long[] maxima, long[] minima, long operations) {
            this.maxima = maxima;
            this.minima = minima;
            this.operations = operations;
        }

        public long[] maxima() {
            return maxima;
        }

        public long[] minima() {
            return minima;
        }

        /** Number of complete windows; zero when the data is shorter than k. */
        public int count() {
            return maxima.length;
        }

        /**
         * Brute force: one per price read per window.
         * Deque: one per push, one per pop, plus two answer writes per window.
         */
        public long operations() {
            return operations;
        }
    }

    /**
     * Brute force: rebuild every window from scratch and rescan all k prices.
     * O(n*k) time, O(1) extra space beyond the output arrays.
     * Correct because nothing is carried between windows, so no stale candidate can survive.
     */
    public static Result brute(long[] prices, int k) {
        validate(prices, k);
        int count = Math.max(0, prices.length - k + 1);
        long[] maxima = new long[count];
        long[] minima = new long[count];
        long operations = 0;

        for (int start = 0; start < count; start++) {
            long max = prices[start];
            long min = prices[start];
            operations++;
            for (int i = start + 1; i < start + k; i++) {
                operations++;
                if (prices[i] > max) {
                    max = prices[i];
                }
                if (prices[i] < min) {
                    min = prices[i];
                }
            }
            maxima[start] = max;
            minima[start] = min;
        }
        return new Result(maxima, minima, operations);
    }

    /**
     * Technique: two monotone index deques in k-slot rings; drop weaker values from the back and let the front expire with its window.
     * Time: O(n), because each index is pushed once and popped at most once; extra space is O(k).
     * Correctness: the front is always the best live candidate, since a newer stronger price evicts older weaker values that can never outlive it.
     */
    public static Result deque(long[] prices, int k) {
        validate(prices, k);
        int count = prices.length - k + 1;
        if (count <= 0) {
            return new Result(new long[0], new long[0], 0);
        }

        long[] maxima = new long[count];
        long[] minima = new long[count];
        IndexDeque maxDeque = new IndexDeque(k);
        IndexDeque minDeque = new IndexDeque(k);
        long operations = 0;

        for (int i = 0; i < prices.length; i++) {
            int windowStart = i - k + 1;

            // Drop indices that have just left the window.
            while (!maxDeque.isEmpty() && maxDeque.first() < windowStart) {
                maxDeque.removeFirst();
                operations++;
            }
            while (!minDeque.isEmpty() && minDeque.first() < windowStart) {
                minDeque.removeFirst();
                operations++;
            }

            // A new higher price makes every smaller candidate behind it useless.
            while (!maxDeque.isEmpty() && prices[maxDeque.last()] <= prices[i]) {
                maxDeque.removeLast();
                operations++;
            }
            maxDeque.addLast(i);
            operations++;

            // A new lower price makes every larger candidate behind it useless.
            while (!minDeque.isEmpty() && prices[minDeque.last()] >= prices[i]) {
                minDeque.removeLast();
                operations++;
            }
            minDeque.addLast(i);
            operations++;

            if (i >= k - 1) {
                maxima[i - k + 1] = prices[maxDeque.first()];
                minima[i - k + 1] = prices[minDeque.first()];
                operations += 2;
            }
        }
        return new Result(maxima, minima, operations);
    }

    private static void validate(long[] prices, int k) {
        if (prices == null) {
            throw new IllegalArgumentException("prices are required");
        }
        if (k <= 0) {
            throw new IllegalArgumentException("window size must be positive: " + k);
        }
        for (long price : prices) {
            if (price <= 0) {
                throw new IllegalArgumentException("prices must be positive: " + price);
            }
        }
    }

    /**
     * Fixed-capacity circular array used as a deque of indices.
     * first, last, addLast, removeFirst and removeLast are O(1); k slots suffice because
     * a window never contains more than k indices.
     * Correct because head plus size locates both ends modulo the array length.
     */
    private static final class IndexDeque {
        private final int[] items;
        private int head;
        private int size;

        IndexDeque(int capacity) {
            if (capacity <= 0) {
                throw new IllegalArgumentException("capacity must be positive: " + capacity);
            }
            this.items = new int[capacity];
        }

        boolean isEmpty() {
            return size == 0;
        }

        int first() {
            return items[head];
        }

        int last() {
            return items[(head + size - 1) % items.length];
        }

        void addLast(int value) {
            if (size == items.length) {
                throw new IllegalStateException("index deque is full");
            }
            items[(head + size) % items.length] = value;
            size++;
        }

        int removeFirst() {
            int value = items[head];
            head = (head + 1) % items.length;
            size--;
            return value;
        }

        int removeLast() {
            int index = (head + size - 1) % items.length;
            int value = items[index];
            size--;
            return value;
        }
    }
}

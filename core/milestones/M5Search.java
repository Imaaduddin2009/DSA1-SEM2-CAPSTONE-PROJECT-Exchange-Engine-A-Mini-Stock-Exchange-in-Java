package core.milestones;

/**
 * Milestone 5: binary search (lower/upper bound) and search on the answer.
 * Both parts use long prices, quantities and costs.
 */
public final class M5Search {
    private M5Search() {
    }

    /** An index answer plus the number of comparisons used to find it. */
    public static final class Bound {
        private final int index;
        private final long operations;

        Bound(int index, long operations) {
            this.index = index;
            this.operations = operations;
        }

        public int index() {
            return index;
        }

        public long operations() {
            return operations;
        }
    }

    /** M5a: first index whose value is >= target, or length when none exists. */
    public static Bound lowerBound(long[] sorted, long target) {
        requireSorted(sorted);
        int low = 0;
        int high = sorted.length;
        long operations = 0;
        // Invariant: the answer is always between low and high (as a half-open range).
        while (low < high) {
            int mid = (low + high) >>> 1;
            operations++;
            if (sorted[mid] < target) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return new Bound(low, operations);
    }

    /** M5a: first index whose value is > target, or length when none exists. */
    public static Bound upperBound(long[] sorted, long target) {
        requireSorted(sorted);
        int low = 0;
        int high = sorted.length;
        long operations = 0;
        // Invariant: the answer is always between low and high (as a half-open range).
        while (low < high) {
            int mid = (low + high) >>> 1;
            operations++;
            if (sorted[mid] <= target) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return new Bound(low, operations);
    }

    /** M5a brute force: read from the left until the first value >= target. O(n). */
    public static Bound lowerBoundLinear(long[] sorted, long target) {
        long operations = 0;
        for (int i = 0; i < sorted.length; i++) {
            operations++;
            if (sorted[i] >= target) {
                return new Bound(i, operations);
            }
        }
        return new Bound(sorted.length, operations);
    }

    /** M5a brute force: read from the left until the first value > target. O(n). */
    public static Bound upperBoundLinear(long[] sorted, long target) {
        long operations = 0;
        for (int i = 0; i < sorted.length; i++) {
            operations++;
            if (sorted[i] > target) {
                return new Bound(i, operations);
            }
        }
        return new Bound(sorted.length, operations);
    }

    /** Quantity, its cost, and the operation count for one fill calculation. */
    public static final class FillResult {
        private final long quantity;
        private final long cost;
        private final long operations;

        FillResult(long quantity, long cost, long operations) {
            this.quantity = quantity;
            this.cost = cost;
            this.operations = operations;
        }

        public long quantity() {
            return quantity;
        }

        public long cost() {
            return cost;
        }

        public long operations() {
            return operations;
        }

        @Override
        public String toString() {
            return "quantity=" + quantity + " cost=" + cost + " operations=" + operations;
        }
    }

    /**
     * M5b: ask levels plus the monotone affordability test.
     * brute fills candidate quantities 1,2,3,... until the first failure.
     * binary searches the largest affordable quantity.
     */
    public static final class FillSearch {
        private final long[] prices;
        private final long[] quantities;
        private long operations;

        public FillSearch(long[] prices, long[] quantities) {
            validate(prices, quantities);
            this.prices = prices.clone();
            this.quantities = quantities.clone();
        }

        public long totalQuantity() {
            long total = 0;
            for (long quantity : quantities) {
                total += quantity;
            }
            return total;
        }

        /**
         * Brute force: test q = 1, 2, 3, ... until affordability fails.
         * O(total * levels) time, O(1) extra space.
         * Correct because the predicate is monotone, so the last success before the first
         * failure is the largest affordable quantity.
         */
        public FillResult brute(long limit) {
            operations = 0;
            long total = totalQuantity();
            long bestQuantity = 0;
            long bestCost = 0;
            for (long candidate = 1; candidate <= total; candidate++) {
                long cost = affordableCost(candidate, limit);
                if (cost < 0) {
                    break;
                }
                bestQuantity = candidate;
                bestCost = cost;
            }
            return new FillResult(bestQuantity, bestCost, operations);
        }

        /**
         * Search on the answer: binary search the quantity, testing cost(q) <= limit * q.
         * O(levels * log(total)) time, O(1) extra space.
         * Correct because average price never falls as quantity grows (levels are sorted),
         * so the predicate is true on a prefix and false afterwards; the search keeps that
         * boundary between low and high.
         */
        public FillResult binary(long limit) {
            operations = 0;
            long low = 0;
            long high = totalQuantity();
            long costAtLow = 0;
            // Invariant: the answer is always between low and high; low itself is affordable.
            while (low < high) {
                long mid = low + (high - low + 1) / 2;
                long cost = affordableCost(mid, limit);
                if (cost >= 0) {
                    low = mid;
                    costAtLow = cost;
                } else {
                    high = mid - 1;
                }
            }
            return new FillResult(low, costAtLow, operations);
        }

        private long affordableCost(long quantity, long limit) {
            operations++;
            long cost = costOf(quantity);
            if (cost < 0) {
                return -1;
            }
            return cost <= Math.multiplyExact(limit, quantity) ? cost : -1;
        }

        /** Cheapest way to buy exactly {@code quantity}: fill the lowest asks first. */
        private long costOf(long quantity) {
            long remaining = quantity;
            long cost = 0;
            for (int i = 0; i < prices.length && remaining > 0; i++) {
                operations++;
                long take = Math.min(remaining, quantities[i]);
                cost = Math.addExact(cost, Math.multiplyExact(take, prices[i]));
                remaining -= take;
            }
            return remaining == 0 ? cost : -1;
        }
    }

    private static void validate(long[] prices, long[] quantities) {
        if (prices == null || quantities == null) {
            throw new IllegalArgumentException("prices and quantities are required");
        }
        if (prices.length != quantities.length) {
            throw new IllegalArgumentException("levels must have one quantity each");
        }
        long previous = 0;
        for (int i = 0; i < prices.length; i++) {
            if (prices[i] <= 0) {
                throw new IllegalArgumentException("prices must be positive: " + prices[i]);
            }
            if (quantities[i] <= 0) {
                throw new IllegalArgumentException("quantities must be positive: " + quantities[i]);
            }
            if (i > 0 && prices[i] < previous) {
                throw new IllegalArgumentException("levels must be in non-decreasing price order");
            }
            previous = prices[i];
        }
    }

    private static void requireSorted(long[] sorted) {
        if (sorted == null) {
            throw new IllegalArgumentException("array is required");
        }
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] < sorted[i - 1]) {
                throw new IllegalArgumentException("binary search needs a non-decreasing array");
            }
        }
    }
}

package core.milestones;

/**
 * Milestone 3: cumulative ask depth.
 * Levels arrive in non-decreasing price order; both versions answer
 * "how much quantity is available at or below price P".
 */
public final class M3Depth {
    private M3Depth() {
    }

    /**
     * Brute force: for every query, walk all levels and re-add the ones at or below P.
     * O(n) per query, O(1) extra space.
     * Correct because nothing is cached, so each answer is built from the raw quantities.
     */
    public static final class BruteDepth {
        private final long[] prices;
        private final long[] quantities;
        private long operations;
        private long queries;

        public BruteDepth(long[] prices, long[] quantities) {
            validate(prices, quantities);
            this.prices = prices.clone();
            this.quantities = quantities.clone();
        }

        public long volumeAtOrBelow(long price) {
            queries++;
            long total = 0;
            for (int i = 0; i < prices.length; i++) {
                operations++;
                if (prices[i] <= price) {
                    total += quantities[i];
                }
            }
            return total;
        }

        public long operations() {
            return operations;
        }

        public long queries() {
            return queries;
        }
    }

    /**
     * Prefix sums over price: aggregate quantity per price, then one running-total pass.
     * Build O(n + priceRange), query O(1), memory O(priceRange).
     * Correct because depth[P] always holds the sum of every level with price <= P.
     */
    public static final class PrefixDepth {
        private final long[] depth;
        private final long minPrice;
        private final long maxPrice;
        private final long total;
        private long buildOperations;
        private long queries;
        private long queryOperations;

        public PrefixDepth(long[] prices, long[] quantities) {
            validate(prices, quantities);
            if (prices.length == 0) {
                this.depth = new long[0];
                this.minPrice = 0;
                this.maxPrice = -1;
                this.total = 0;
                return;
            }

            long low = prices[0];
            long high = prices[prices.length - 1];
            long sizeLong = high - low + 1;
            if (sizeLong > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("price range too wide for an array: " + sizeLong);
            }
            int size = (int) sizeLong;

            this.depth = new long[size];
            this.buildOperations += size; // zero-filled slots count as work
            this.minPrice = low;
            this.maxPrice = high;

            for (int i = 0; i < prices.length; i++) {
                depth[(int) (prices[i] - low)] += quantities[i];
                buildOperations++;
            }

            long running = 0;
            for (int i = 0; i < size; i++) {
                running += depth[i];
                depth[i] = running;
                buildOperations++;
            }
            this.total = running;
        }

        public long volumeAtOrBelow(long price) {
            queries++;
            queryOperations++;
            if (depth.length == 0 || price < minPrice) {
                return 0;
            }
            if (price > maxPrice) {
                return total;
            }
            return depth[(int) (price - minPrice)];
        }

        public long buildOperations() {
            return buildOperations;
        }

        public long queryOperations() {
            return queryOperations;
        }

        public long queries() {
            return queries;
        }

        public long total() {
            return total;
        }
    }

    private static void validate(long[] prices, long[] quantities) {
        if (prices == null || quantities == null) {
            throw new IllegalArgumentException("prices and quantities are required");
        }
        if (prices.length != quantities.length) {
            throw new IllegalArgumentException("levels must have one quantity each: "
                    + prices.length + " vs " + quantities.length);
        }
        long previousPrice = 0;
        for (int i = 0; i < prices.length; i++) {
            if (prices[i] <= 0) {
                throw new IllegalArgumentException("prices must be positive: " + prices[i]);
            }
            if (quantities[i] <= 0) {
                throw new IllegalArgumentException("quantities must be positive: " + quantities[i]);
            }
            if (i > 0 && prices[i] < previousPrice) {
                throw new IllegalArgumentException("levels must be in non-decreasing price order");
            }
            previousPrice = prices[i];
        }
    }
}

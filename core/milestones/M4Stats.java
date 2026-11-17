package core.milestones;

/**
 * Milestone 4: moving average and volatility (population standard deviation)
 * over the last k trade prices.
 * Volatility = sqrt(average of squares - (average) ^ 2), so it is the population
 * standard deviation, i.e. divide by k, not by k - 1.
 */
public final class M4Stats {
    private M4Stats() {
    }

    /** Mean and volatility of one full window. */
    public static final class Window {
        private final double mean;
        private final double volatility;

        Window(double mean, double volatility) {
            this.mean = mean;
            this.volatility = volatility;
        }

        public double mean() {
            return mean;
        }

        public double volatility() {
            return volatility;
        }

        @Override
        public String toString() {
            return "mean=" + mean + " volatility=" + volatility;
        }
    }

    /** All windows of one series plus the operation count that produced them. */
    public static final class Series {
        private final Window[] windows;
        private final long operations;

        Series(Window[] windows, long operations) {
            this.windows = windows;
            this.operations = operations;
        }

        public Window[] windows() {
            return windows;
        }

        public int count() {
            return windows.length;
        }

        public long operations() {
            return operations;
        }
    }

    /**
     * Brute force: for every window, sum its k prices and then walk it again for squared
     * deviations. O(n*k) time, O(1) extra space per window.
     * Correct because each window is recomputed from its own elements, so no stale state exists.
     */
    public static Series brute(long[] prices, int k) {
        validate(prices, k);
        int count = Math.max(0, prices.length - k + 1);
        Window[] windows = new Window[count];
        long operations = 0;

        for (int start = 0; start < count; start++) {
            long sum = 0;
            for (int i = start; i < start + k; i++) {
                operations++;
                sum += prices[i];
            }
            double mean = (double) sum / k;

            double squared = 0;
            for (int i = start; i < start + k; i++) {
                operations++;
                double deviation = prices[i] - mean;
                squared += deviation * deviation;
            }
            windows[start] = new Window(mean, Math.sqrt(squared / k));
        }
        return new Series(windows, operations);
    }

    /**
     * Sliding window: keep sum and sum of squares of (price - baseline) in long, adding the
     * newest and subtracting the oldest. O(n) time, O(1) extra space.
     * Correct because an add followed by an equal remove keeps both totals equal to the
     * current window's sum, and variance is unchanged by subtracting a fixed baseline.
     */
    public static Series sliding(long[] prices, int k) {
        validate(prices, k);
        int count = Math.max(0, prices.length - k + 1);
        Window[] windows = new Window[count];

        // Subtracting one fixed price keeps squares small even near Integer.MAX_VALUE.
        long baseline = prices.length == 0 ? 0L : prices[0];
        long sum = 0;
        long sumOfSquares = 0;
        long operations = 0;

        for (int i = 0; i < prices.length; i++) {
            long shifted = prices[i] - baseline;
            sum += shifted;
            sumOfSquares = Math.addExact(sumOfSquares, Math.multiplyExact(shifted, shifted));
            operations += 2;

            if (i >= k) {
                long leaving = prices[i - k] - baseline;
                sum -= leaving;
                sumOfSquares -= leaving * leaving;
                operations += 2;
            }

            if (i >= k - 1) {
                double meanShifted = (double) sum / k;
                double variance = (double) sumOfSquares / k - meanShifted * meanShifted;
                if (variance < 0) {
                    variance = 0; // floating point can dip below zero for a constant window
                }
                windows[i - k + 1] = new Window(baseline + meanShifted, Math.sqrt(variance));
                operations++;
            }
        }
        return new Series(windows, operations);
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
}

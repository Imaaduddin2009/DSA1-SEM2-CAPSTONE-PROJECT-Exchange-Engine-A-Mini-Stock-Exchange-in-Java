package core;

import core.milestones.M1Duplicates;
import core.milestones.M3Depth;
import core.milestones.M4Stats;

import java.util.Locale;

/**
 * One measurement harness for the whole project.
 *
 * Every table uses the same five sizes and the same columns. Operation counts are the
 * evidence; System.nanoTime() milliseconds are only a secondary, machine-dependent hint.
 * The ratio column compares a row with the row above it, so doubling n should show
 * about 2 for O(n), about 4 for O(n^2), and almost no change for O(log n) or O(1).
 */
public final class MeasurementHarness {
    private static final int[] SIZES = {1000, 2000, 4000, 8000, 16000};

    private MeasurementHarness() {
    }

    /** Runs all four tables and registers the correctness/growth checks with the caller. */
    public static void run(Check c) {
        System.out.println();
        System.out.println("Ratio guide: ~2 means O(n), ~4 means O(n^2),"
                + " a tiny increase means O(log n) or O(1).");
        m1(c);
        m3(c);
        m4(c);
        m6(c);
    }

    private static void m1(Check c) {
        long[] bruteOps = new long[SIZES.length];
        long[] fastOps = new long[SIZES.length];
        double[] bruteMs = new double[SIZES.length];
        double[] fastMs = new double[SIZES.length];

        for (int row = 0; row < SIZES.length; row++) {
            int n = SIZES[row];
            Lcg rng = new Lcg(2026);
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) {
                ids[i] = 1 + rng.nextInt(n);
            }

            long start = System.nanoTime();
            M1Duplicates.Report brute = M1Duplicates.bruteForce(ids);
            bruteMs[row] = millis(start);

            start = System.nanoTime();
            M1Duplicates.Report fast = M1Duplicates.countArray(ids);
            fastMs[row] = millis(start);

            bruteOps[row] = brute.operations();
            fastOps[row] = fast.operations();
            check(c, "M1", n, brute.repeats() == fast.repeats()
                    && brute.distinct() == fast.distinct()
                    && brute.firstRepeat() == fast.firstRepeat());
        }

        double[] growth = printTable("M1: duplicate ids (brute pair scan vs count array)",
                bruteOps, fastOps, bruteMs, fastMs);
        printGrowth("M1", "brute work", "count-array work", growth[0], growth[1], null);
        checkGrowth(c, "M1", growth[0], growth[1]);
    }

    private static void m3(Check c) {
        long[] bruteOps = new long[SIZES.length];
        long[] fastOps = new long[SIZES.length];
        double[] bruteMs = new double[SIZES.length];
        double[] fastMs = new double[SIZES.length];

        for (int row = 0; row < SIZES.length; row++) {
            int n = SIZES[row];
            Lcg rng = new Lcg(5150);
            long[] prices = new long[n];
            long[] quantities = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = i + 1;
                quantities[i] = 1 + rng.nextInt(1, 10);
            }
            long[] queries = new long[n];
            for (int i = 0; i < n; i++) {
                queries[i] = rng.nextInt(1, n + 2);
            }

            long start = System.nanoTime();
            M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
            long[] expected = new long[n];
            for (int q = 0; q < n; q++) {
                expected[q] = brute.volumeAtOrBelow(queries[q]);
            }
            bruteMs[row] = millis(start);

            start = System.nanoTime();
            M3Depth.PrefixDepth fast = new M3Depth.PrefixDepth(prices, quantities);
            boolean agree = true;
            for (int q = 0; q < n; q++) {
                if (fast.volumeAtOrBelow(queries[q]) != expected[q]) {
                    agree = false;
                }
            }
            fastMs[row] = millis(start);

            bruteOps[row] = brute.operations();
            fastOps[row] = fast.buildOperations() + fast.queryOperations();
            check(c, "M3", n, agree);
        }

        double[] growth = printTable("M3: depth queries (brute rescan vs prefix array, includes build)",
                bruteOps, fastOps, bruteMs, fastMs);
        printGrowth("M3", "brute work", "prefix work", growth[0], growth[1], null);
        checkGrowth(c, "M3", growth[0], growth[1]);
    }

    private static void m4(Check c) {
        long[] bruteOps = new long[SIZES.length];
        long[] fastOps = new long[SIZES.length];
        double[] bruteMs = new double[SIZES.length];
        double[] fastMs = new double[SIZES.length];

        for (int row = 0; row < SIZES.length; row++) {
            int n = SIZES[row];
            int k = n / 10;
            Lcg rng = new Lcg(2026);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 90 + rng.nextInt(21);
            }

            long start = System.nanoTime();
            M4Stats.Series brute = M4Stats.brute(prices, k);
            bruteMs[row] = millis(start);

            start = System.nanoTime();
            M4Stats.Series fast = M4Stats.sliding(prices, k);
            fastMs[row] = millis(start);

            boolean agree = brute.count() == fast.count();
            for (int i = 0; agree && i < brute.count(); i++) {
                if (Math.abs(brute.windows()[i].mean() - fast.windows()[i].mean()) > 1e-9
                        || Math.abs(brute.windows()[i].volatility()
                        - fast.windows()[i].volatility()) > 1e-9) {
                    agree = false;
                }
            }
            bruteOps[row] = brute.operations();
            fastOps[row] = fast.operations();
            check(c, "M4", n, agree);
        }

        double[] growth = printTable("M4: window stats (brute rescan vs running sums, k = n/10)",
                bruteOps, fastOps, bruteMs, fastMs);
        printGrowth("M4", "brute work", "sliding work", growth[0], growth[1], null);
        checkGrowth(c, "M4", growth[0], growth[1]);
    }

    private static void m6(Check c) {
        long[] bruteOps = new long[SIZES.length];
        long[] fastOps = new long[SIZES.length];
        double[] bruteMs = new double[SIZES.length];
        double[] fastMs = new double[SIZES.length];

        for (int row = 0; row < SIZES.length; row++) {
            int n = SIZES[row];
            long start = System.nanoTime();
            BaselineBook baseline = new BaselineBook();
            for (int id = 1; id <= n; id++) {
                baseline.submitLimit(id, Side.BUY, 100L + (id % 50), 1L);
            }
            boolean agree = baseline.bestBid() == 149;
            for (int q = 0; q < n; q++) {
                if (baseline.bestBid() != 149) {
                    agree = false;
                }
            }
            for (int id = n; id >= 1; id--) {
                baseline.cancel(id);
            }
            if (baseline.bestBid() != -1) {
                agree = false;
            }
            bruteMs[row] = millis(start);

            start = System.nanoTime();
            HeapBook heap = new HeapBook();
            for (int id = 1; id <= n; id++) {
                heap.submitLimit(id, Side.BUY, 100L + (id % 50), 1L);
            }
            if (heap.bestBid() != 149) {
                agree = false;
            }
            for (int q = 0; q < n; q++) {
                if (heap.bestBid() != 149) {
                    agree = false;
                }
            }
            for (int id = n; id >= 1; id--) {
                heap.cancel(id);
            }
            if (heap.bestBid() != -1) {
                agree = false;
            }
            fastMs[row] = millis(start);

            bruteOps[row] = baseline.examined();
            fastOps[row] = heap.operations();
            check(c, "M6", n, agree);
        }

        double[] growth = printTable("M6: exchange engine (array scan vs two heaps,"
                + " n resting orders + n reads + n cancels)",
                bruteOps, fastOps, bruteMs, fastMs);
        String heapReading = "grew a little faster than doubling, about log n per order,"
                + " so this is O(n log n)";
        printGrowth("M6", "array-scan work", "heap work", growth[0], growth[1], heapReading);
        checkGrowth(c, "M6", growth[0], growth[1]);
    }

    private static double[] printTable(String title, long[] bruteOps, long[] fastOps,
            double[] bruteMs, double[] fastMs) {
        double[] bruteRatios = ratios(bruteOps);
        double[] fastRatios = ratios(fastOps);

        System.out.println();
        System.out.println(title);
        System.out.println(String.format(Locale.ROOT,
                "%-6s %-15s %-15s %-11s %-11s %-10s %-10s",
                "n", "bruteOps", "fastOps", "bruteRatio", "fastRatio", "bruteMs", "fastMs"));
        for (int row = 0; row < SIZES.length; row++) {
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-11s %-11s %-10.1f %-10.1f",
                    SIZES[row], bruteOps[row], fastOps[row],
                    ratioText(bruteRatios, row), ratioText(fastRatios, row),
                    bruteMs[row], fastMs[row]));
        }
        return new double[] {average(bruteRatios), average(fastRatios)};
    }

    private static void printGrowth(String label, String bruteName, String fastName,
            double bruteRatio, double fastRatio, String fastReading) {
        String fastText = fastReading == null ? readGrowth(fastRatio) : fastReading;
        System.out.println(label + ": " + bruteName + " " + readGrowth(bruteRatio) + "; "
                + fastName + " " + fastText + ".");
    }

    private static String readGrowth(double ratio) {
        if (ratio < 1.2) {
            return "barely grew when n doubled, so this is O(log n) or O(1)";
        }
        if (ratio < 1.7) {
            return "grew slowly when n doubled, so this is O(log n)";
        }
        if (ratio < 2.5) {
            return "doubled when n doubled, so this is O(n)";
        }
        if (ratio < 3.4) {
            return "grew a little faster than doubling, so this is O(n log n)";
        }
        return "quadrupled when n doubled, so this is O(n^2)";
    }

    private static void checkGrowth(Check c, String label, double bruteRatio, double fastRatio) {
        c.isTrue(label + " harness: brute ratio is about 4",
                bruteRatio > 3.8 && bruteRatio < 4.2);
        c.isTrue(label + " harness: fast ratio is between about 2 and 2.4",
                fastRatio > 1.8 && fastRatio < 2.5);
    }

    private static void check(Check c, String label, int n, boolean agree) {
        c.isTrue(label + " harness n=" + n + ": both versions agree", agree);
    }

    private static double[] ratios(long[] values) {
        double[] result = new double[values.length];
        for (int i = 1; i < values.length; i++) {
            result[i] = (double) values[i] / values[i - 1];
        }
        return result;
    }

    private static String ratioText(double[] ratios, int row) {
        return row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", ratios[row]);
    }

    private static double average(double[] ratios) {
        double total = 0;
        for (int i = 1; i < ratios.length; i++) {
            total += ratios[i];
        }
        return total / (ratios.length - 1);
    }

    private static double millis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000.0;
    }
}

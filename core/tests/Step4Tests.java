package core.tests;

import core.Check;
import core.Lcg;
import core.milestones.M3Depth;
import core.milestones.M4Stats;

import java.util.Locale;

/** Step 4 checks: Milestone 3 (prefix depth) and Milestone 4 (sliding window statistics). */
public final class Step4Tests {
    private Step4Tests() {
    }

    public static int run() {
        System.out.println("=== Step 4: Milestone 3 depth + Milestone 4 window stats ===");
        Check c = new Check(System.out, "step4-m3-m4");
        m3Golden(c);
        m3Edges(c);
        m3Agreement(c);
        m3Doubling(c);
        m4Golden(c);
        m4Edges(c);
        m4Agreement(c);
        m4Doubling(c);
        return c.summary();
    }

    private static void m3Golden(Check c) {
        long[] prices = {100L, 101L, 103L, 105L};
        long[] quantities = {5L, 10L, 4L, 8L};
        M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
        M3Depth.PrefixDepth prefix = new M3Depth.PrefixDepth(prices, quantities);

        c.equal("M3 prefix: at or below 103 is 19", 19, prefix.volumeAtOrBelow(103));
        c.equal("M3 prefix: at or below 102 is 15", 15, prefix.volumeAtOrBelow(102));
        c.equal("M3 prefix: at or below 99 is 0", 0, prefix.volumeAtOrBelow(99));
        c.equal("M3 prefix: at or below 105 is 27", 27, prefix.volumeAtOrBelow(105));
        c.equal("M3 prefix: at or below 104 is 19", 19, prefix.volumeAtOrBelow(104));
        c.equal("M3 prefix: beyond the last level is 27", 27, prefix.volumeAtOrBelow(999));
        c.equal("M3 prefix: negative price is 0", 0, prefix.volumeAtOrBelow(-1));
        c.equal("M3 prefix: total volume is 27", 27, prefix.total());

        c.equal("M3 brute: at or below 103 is 19", 19, brute.volumeAtOrBelow(103));
        c.equal("M3 brute: at or below 102 is 15", 15, brute.volumeAtOrBelow(102));
        c.equal("M3 brute: at or below 99 is 0", 0, brute.volumeAtOrBelow(99));
        c.equal("M3 brute: at or below 105 is 27", 27, brute.volumeAtOrBelow(105));

        c.equal("M3 counter: brute re-adds 4 levels per query (4 queries = 16)", 16,
                brute.operations());
        c.equal("M3 counter: prefix build = 4 levels + 6 clears + 6 prefix steps", 16,
                prefix.buildOperations());
        c.equal("M3 counter: prefix query is one array access", 7, prefix.queryOperations());
    }

    private static void m3Edges(Check c) {
        M3Depth.BruteDepth emptyBrute = new M3Depth.BruteDepth(new long[0], new long[0]);
        M3Depth.PrefixDepth emptyPrefix = new M3Depth.PrefixDepth(new long[0], new long[0]);
        c.equal("M3 empty: prefix answers 0", 0, emptyPrefix.volumeAtOrBelow(100));
        c.equal("M3 empty: brute answers 0", 0, emptyBrute.volumeAtOrBelow(100));
        c.equal("M3 empty: no build work", 0, emptyPrefix.buildOperations());
        c.equal("M3 empty: total is 0", 0, emptyPrefix.total());

        M3Depth.PrefixDepth single = new M3Depth.PrefixDepth(new long[] {50L}, new long[] {7L});
        c.equal("M3 single: below the level is 0", 0, single.volumeAtOrBelow(49));
        c.equal("M3 single: at the level is 7", 7, single.volumeAtOrBelow(50));
        c.equal("M3 single: above the level is 7", 7, single.volumeAtOrBelow(51));

        M3Depth.PrefixDepth duplicate = new M3Depth.PrefixDepth(
                new long[] {100L, 100L, 101L}, new long[] {3L, 4L, 5L});
        c.equal("M3 duplicate price levels add up at 100", 7, duplicate.volumeAtOrBelow(100));
        c.equal("M3 duplicate price levels add up at 101", 12, duplicate.volumeAtOrBelow(101));

        M3Depth.PrefixDepth big = new M3Depth.PrefixDepth(
                new long[] {100L, 101L}, new long[] {2000000000L, 2000000000L});
        c.equal("M3 large quantities exceed int range", 4000000000L, big.volumeAtOrBelow(101));

        c.isTrue("M3 rejects decreasing prices",
                rejects(() -> new M3Depth.PrefixDepth(
                        new long[] {101L, 100L}, new long[] {1L, 1L})));
        c.isTrue("M3 rejects zero quantity",
                rejects(() -> new M3Depth.BruteDepth(
                        new long[] {100L}, new long[] {0L})));
        c.isTrue("M3 rejects mismatched arrays",
                rejects(() -> new M3Depth.PrefixDepth(
                        new long[] {100L, 101L}, new long[] {1L})));
    }

    private static void m3Agreement(Check c) {
        Lcg rng = new Lcg(5150);
        boolean allAgree = true;
        for (int trial = 0; trial < 100; trial++) {
            int n = rng.nextInt(0, 50);
            long[] prices = new long[n];
            long[] quantities = new long[n];
            long price = 1 + rng.nextInt(1, 100);
            for (int i = 0; i < n; i++) {
                prices[i] = price;
                quantities[i] = 1 + rng.nextInt(1, 100);
                price += 1 + rng.nextInt(0, 3);
            }
            M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
            M3Depth.PrefixDepth prefix = new M3Depth.PrefixDepth(prices, quantities);
            for (int q = 0; q < 20; q++) {
                long query = rng.nextInt(0, (int) price + 2);
                if (brute.volumeAtOrBelow(query) != prefix.volumeAtOrBelow(query)) {
                    allAgree = false;
                }
            }
        }
        c.isTrue("M3 agreement: 100 random level sets x 20 queries", allAgree);
    }

    private static void m3Doubling(Check c) {
        int[] sizes = {1000, 2000, 4000, 8000};
        long[] bruteOps = new long[sizes.length];
        long[] prefixOps = new long[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            Lcg rng = new Lcg(2026);
            long[] prices = new long[n];
            long[] quantities = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = i + 1;
                quantities[i] = 1 + rng.nextInt(1, 10);
            }
            M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
            M3Depth.PrefixDepth prefix = new M3Depth.PrefixDepth(prices, quantities);

            long[] queries = new long[n];
            long[] expected = new long[n];
            for (int q = 0; q < n; q++) {
                queries[q] = 1 + rng.nextInt(n + 2);
                expected[q] = brute.volumeAtOrBelow(queries[q]);
            }
            bruteOps[row] = brute.operations();

            boolean agree = true;
            for (int q = 0; q < n; q++) {
                if (prefix.volumeAtOrBelow(queries[q]) != expected[q]) {
                    agree = false;
                }
            }
            prefixOps[row] = prefix.buildOperations() + prefix.queryOperations();
            c.isTrue("M3 doubling n=" + n + ": all " + n + " queries agree", agree);
        }

        double[] bruteRatios = new double[sizes.length];
        double[] prefixRatios = new double[sizes.length];
        for (int row = 1; row < sizes.length; row++) {
            bruteRatios[row] = (double) bruteOps[row] / bruteOps[row - 1];
            prefixRatios[row] = (double) prefixOps[row] / prefixOps[row - 1];
        }

        System.out.println();
        System.out.println("M3: n levels, n queries");
        System.out.println("n      bruteOps        prefixOps       bruteRatio  prefixRatio");
        for (int row = 0; row < sizes.length; row++) {
            String bruteRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", bruteRatios[row]);
            String prefixRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", prefixRatios[row]);
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-11s %-11s",
                    sizes[row], bruteOps[row], prefixOps[row], bruteRatio, prefixRatio));
        }

        boolean bruteQuadratic = true;
        boolean prefixLinear = true;
        for (int row = 1; row < sizes.length; row++) {
            if (bruteRatios[row] < 3.9 || bruteRatios[row] > 4.1) {
                bruteQuadratic = false;
            }
            if (prefixRatios[row] < 1.5 || prefixRatios[row] > 2.2) {
                prefixLinear = false;
            }
        }
        c.isTrue("M3 experiment: brute queries are quadratic (4x)", bruteQuadratic);
        c.isTrue("M3 experiment: prefix build + queries is linear (2x)", prefixLinear);
        c.isTrue("M3 experiment: at n=8000 prefix is over 1000x cheaper",
                bruteOps[sizes.length - 1] > 1000 * prefixOps[sizes.length - 1]);
    }

    private static void m4Golden(Check c) {
        long[] prices = {100L, 102L, 101L, 105L, 103L};
        M4Stats.Series brute = M4Stats.brute(prices, 3);
        M4Stats.Series sliding = M4Stats.sliding(prices, 3);

        c.equal("M4: five prices with k=3 give three windows", 3, sliding.count());
        c.equal("M4 sliding: first mean 101.00", 101.0, sliding.windows()[0].mean(), 1e-9);
        c.equal("M4 sliding: second mean 308/3", 308.0 / 3.0, sliding.windows()[1].mean(), 1e-9);
        c.equal("M4 sliding: third mean 103.00", 103.0, sliding.windows()[2].mean(), 1e-9);
        c.equal("M4 sliding: first volatility sqrt(2/3)", Math.sqrt(2.0 / 3.0),
                sliding.windows()[0].volatility(), 1e-9);
        c.equal("M4 sliding: second volatility sqrt(26/9)", Math.sqrt(26.0 / 9.0),
                sliding.windows()[1].volatility(), 1e-9);
        c.equal("M4 sliding: third volatility sqrt(8/3)", Math.sqrt(8.0 / 3.0),
                sliding.windows()[2].volatility(), 1e-9);

        c.equal("M4: averages format as the reference", "101.00, 102.67, 103.00",
                formatted(sliding, true));
        c.equal("M4: volatility formats as the reference", "0.82, 1.70, 1.63",
                formatted(sliding, false));

        c.equal("M4 brute: three windows", 3, brute.count());
        boolean same = true;
        for (int i = 0; i < sliding.count(); i++) {
            if (Math.abs(brute.windows()[i].mean() - sliding.windows()[i].mean()) > 1e-9
                    || Math.abs(brute.windows()[i].volatility()
                    - sliding.windows()[i].volatility()) > 1e-9) {
                same = false;
            }
        }
        c.isTrue("M4: brute and sliding agree on all windows", same);

        c.equal("M4 counter: brute reads 2 * 3 prices * 3 windows = 18", 18, brute.operations());
        c.equal("M4 counter: sliding = 10 adds + 4 removes + 3 emissions = 17", 17,
                sliding.operations());
    }

    private static void m4Edges(Check c) {
        M4Stats.Series empty = M4Stats.sliding(new long[0], 3);
        c.equal("M4 empty: no windows", 0, empty.count());
        c.equal("M4 empty: no work", 0, empty.operations());

        M4Stats.Series tooShort = M4Stats.sliding(new long[] {100L, 101L}, 5);
        c.equal("M4 k larger than data: no windows", 0, tooShort.count());

        long[] single = {100L, 105L, 95L};
        M4Stats.Series k1 = M4Stats.sliding(single, 1);
        c.equal("M4 k=1: one window per price", 3, k1.count());
        c.equal("M4 k=1: mean equals the price", 105.0, k1.windows()[1].mean(), 1e-12);
        c.equal("M4 k=1: volatility is 0", 0.0, k1.windows()[1].volatility(), 1e-12);

        M4Stats.Series whole = M4Stats.sliding(new long[] {100L, 102L, 101L}, 3);
        c.equal("M4 k=n: exactly one window", 1, whole.count());
        c.equal("M4 k=n: mean 101", 101.0, whole.windows()[0].mean(), 1e-12);

        M4Stats.Series flat = M4Stats.sliding(new long[] {100L, 100L, 100L, 100L}, 3);
        boolean flatZero = true;
        for (M4Stats.Window window : flat.windows()) {
            if (Math.abs(window.volatility()) > 1e-12) {
                flatZero = false;
            }
        }
        c.isTrue("M4 constant prices: volatility clamps to 0", flatZero);

        long[] nearIntLimit = {2000000000L, 2000000001L, 2000000002L};
        M4Stats.Series slidingHuge = M4Stats.sliding(nearIntLimit, 3);
        M4Stats.Series bruteHuge = M4Stats.brute(nearIntLimit, 3);
        c.equal("M4 near int limit: mean survives the long sum", 2000000001.0,
                slidingHuge.windows()[0].mean(), 1e-6);
        c.equal("M4 near int limit: volatility sqrt(2/3)", Math.sqrt(2.0 / 3.0),
                slidingHuge.windows()[0].volatility(), 1e-6);
        c.equal("M4 near int limit: brute agrees", bruteHuge.windows()[0].volatility(),
                slidingHuge.windows()[0].volatility(), 1e-6);

        c.isTrue("M4 rejects k=0", rejects(() -> M4Stats.brute(new long[] {1L}, 0)));
        c.isTrue("M4 rejects k=-2", rejects(() -> M4Stats.sliding(new long[] {1L}, -2)));
        c.isTrue("M4 rejects null prices", rejects(() -> M4Stats.brute(null, 3)));
    }

    private static void m4Agreement(Check c) {
        Lcg rng = new Lcg(9090);
        boolean allAgree = true;
        for (int trial = 0; trial < 200; trial++) {
            int n = rng.nextInt(0, 80);
            int k = rng.nextInt(1, 20);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 1 + rng.nextInt(1, 1000);
            }
            M4Stats.Series brute = M4Stats.brute(prices, k);
            M4Stats.Series sliding = M4Stats.sliding(prices, k);
            if (brute.count() != sliding.count()) {
                allAgree = false;
                continue;
            }
            for (int i = 0; i < brute.count(); i++) {
                if (Math.abs(brute.windows()[i].mean() - sliding.windows()[i].mean()) > 1e-9
                        || Math.abs(brute.windows()[i].volatility()
                        - sliding.windows()[i].volatility()) > 1e-9) {
                    allAgree = false;
                }
            }
        }
        c.isTrue("M4 agreement: 200 random series match brute force", allAgree);
    }

    private static void m4Doubling(Check c) {
        int[] sizes = {1000, 2000, 4000, 8000};
        long[] bruteOps = new long[sizes.length];
        long[] slidingOps = new long[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            int k = n / 10;
            Lcg rng = new Lcg(2026);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 90 + rng.nextInt(21);
            }
            M4Stats.Series brute = M4Stats.brute(prices, k);
            M4Stats.Series sliding = M4Stats.sliding(prices, k);
            bruteOps[row] = brute.operations();
            slidingOps[row] = sliding.operations();

            boolean agree = brute.count() == sliding.count();
            for (int i = 0; agree && i < brute.count(); i++) {
                if (Math.abs(brute.windows()[i].mean() - sliding.windows()[i].mean()) > 1e-9
                        || Math.abs(brute.windows()[i].volatility()
                        - sliding.windows()[i].volatility()) > 1e-9) {
                    agree = false;
                }
            }
            c.isTrue("M4 doubling n=" + n + ", k=" + k + ": every window agrees", agree);
        }

        double[] bruteRatios = new double[sizes.length];
        double[] slidingRatios = new double[sizes.length];
        for (int row = 1; row < sizes.length; row++) {
            bruteRatios[row] = (double) bruteOps[row] / bruteOps[row - 1];
            slidingRatios[row] = (double) slidingOps[row] / slidingOps[row - 1];
        }

        System.out.println();
        System.out.println("M4: n prices, k = n/10");
        System.out.println("n      bruteOps        slidingOps      bruteRatio  slidingRatio");
        for (int row = 0; row < sizes.length; row++) {
            String bruteRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", bruteRatios[row]);
            String slidingRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", slidingRatios[row]);
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-11s %-12s",
                    sizes[row], bruteOps[row], slidingOps[row], bruteRatio, slidingRatio));
        }

        boolean bruteQuadratic = true;
        boolean slidingLinear = true;
        for (int row = 1; row < sizes.length; row++) {
            if (bruteRatios[row] < 3.8 || bruteRatios[row] > 4.1) {
                bruteQuadratic = false;
            }
            if (slidingRatios[row] < 1.7 || slidingRatios[row] > 2.1) {
                slidingLinear = false;
            }
        }
        c.isTrue("M4 experiment: brute grows quadratically when k scales (4x)", bruteQuadratic);
        c.isTrue("M4 experiment: sliding window grows linearly (2x)", slidingLinear);
        c.isTrue("M4 experiment: at n=8000 sliding is over 100x cheaper",
                bruteOps[sizes.length - 1] > 100 * slidingOps[sizes.length - 1]);
    }

    private static String formatted(M4Stats.Series series, boolean means) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < series.count(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            double value = means ? series.windows()[i].mean() : series.windows()[i].volatility();
            text.append(String.format(Locale.ROOT, "%.2f", value));
        }
        return text.toString();
    }

    private static boolean rejects(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }
}

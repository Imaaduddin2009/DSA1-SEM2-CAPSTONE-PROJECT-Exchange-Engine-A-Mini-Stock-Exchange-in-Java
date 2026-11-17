package core.tests;

import core.Check;
import core.Lcg;
import core.milestones.M7Rolling;

import java.util.Arrays;
import java.util.Locale;

/** Step 7 checks: Milestone 7 (rolling maximum/minimum with a monotone deque). */
public final class Step7Tests {
    private Step7Tests() {
    }

    public static int run() {
        System.out.println("=== Step 7: Milestone 7 rolling max/min ===");
        Check c = new Check(System.out, "step7-m7-rolling");
        golden(c);
        edges(c);
        agreement(c);
        doubling(c);
        return c.summary();
    }

    private static void golden(Check c) {
        long[] prices = {100L, 102L, 101L, 105L, 103L};
        M7Rolling.Result brute = M7Rolling.brute(prices, 3);
        M7Rolling.Result deque = M7Rolling.deque(prices, 3);

        c.equal("M7: five prices with k=3 give three windows", 3, deque.count());
        c.equal("M7 maxima are [102, 105, 105]", "[102, 105, 105]",
                Arrays.toString(deque.maxima()));
        c.equal("M7 minima are [100, 101, 101]", "[100, 101, 101]",
                Arrays.toString(deque.minima()));
        c.equal("M7 brute maxima agree", "[102, 105, 105]",
                Arrays.toString(brute.maxima()));
        c.equal("M7 brute minima agree", "[100, 101, 101]",
                Arrays.toString(brute.minima()));

        c.equal("M7 counter: brute reads 3 windows x 3 prices = 9", 9, brute.operations());
        c.equal("M7 counter: deque = 10 pushes + 5 back pops + 1 front pop + 6 answers = 22",
                22, deque.operations());
    }

    private static void edges(Check c) {
        M7Rolling.Result emptyBrute = M7Rolling.brute(new long[0], 3);
        M7Rolling.Result emptyDeque = M7Rolling.deque(new long[0], 3);
        c.equal("M7 empty: brute has no windows", 0, emptyBrute.count());
        c.equal("M7 empty: deque has no windows", 0, emptyDeque.count());
        c.equal("M7 empty: deque does no work", 0, emptyDeque.operations());

        long[] two = {100L, 101L};
        c.equal("M7 k larger than data: brute has no windows", 0,
                M7Rolling.brute(two, 5).count());
        c.equal("M7 k larger than data: deque has no windows", 0,
                M7Rolling.deque(two, 5).count());
        c.equal("M7 k larger than data: deque writes nothing", 0,
                M7Rolling.deque(two, 5).maxima().length);

        long[] single = {100L, 105L, 95L};
        M7Rolling.Result k1 = M7Rolling.deque(single, 1);
        c.equal("M7 k=1: one window per price", 3, k1.count());
        c.equal("M7 k=1: maxima equal the prices", "[100, 105, 95]",
                Arrays.toString(k1.maxima()));
        c.equal("M7 k=1: minima equal the prices", "[100, 105, 95]",
                Arrays.toString(k1.minima()));

        long[] whole = {100L, 102L, 101L};
        M7Rolling.Result kAll = M7Rolling.deque(whole, 3);
        c.equal("M7 k=n: exactly one window", 1, kAll.count());
        c.equal("M7 k=n: maximum is 102", 102, kAll.maxima()[0]);
        c.equal("M7 k=n: minimum is 100", 100, kAll.minima()[0]);

        long[] flat = {100L, 100L, 100L, 100L, 100L};
        M7Rolling.Result flatDeque = M7Rolling.deque(flat, 3);
        c.equal("M7 all equal: every maximum is 100", "[100, 100, 100]",
                Arrays.toString(flatDeque.maxima()));
        c.equal("M7 all equal: every minimum is 100", "[100, 100, 100]",
                Arrays.toString(flatDeque.minima()));
        c.equal("M7 all equal: 6n - 2k = 24 deque operations", 24,
                flatDeque.operations());

        long[] up = {100L, 101L, 102L, 103L, 104L};
        M7Rolling.Result upDeque = M7Rolling.deque(up, 3);
        c.equal("M7 increasing: maxima are the newest price", "[102, 103, 104]",
                Arrays.toString(upDeque.maxima()));
        c.equal("M7 increasing: minima are the oldest price", "[100, 101, 102]",
                Arrays.toString(upDeque.minima()));
        c.equal("M7 increasing: 6n - 3k + 1 = 22 deque operations", 22,
                upDeque.operations());

        long[] down = {104L, 103L, 102L, 101L, 100L};
        M7Rolling.Result downDeque = M7Rolling.deque(down, 3);
        c.equal("M7 decreasing: maxima are the oldest price", "[104, 103, 102]",
                Arrays.toString(downDeque.maxima()));
        c.equal("M7 decreasing: minima are the newest price", "[102, 101, 100]",
                Arrays.toString(downDeque.minima()));
        c.equal("M7 decreasing: 6n - 3k + 1 = 22 deque operations", 22,
                downDeque.operations());

        long top = Long.MAX_VALUE;
        long[] big = {top - 2, top, top - 1};
        M7Rolling.Result bigDeque = M7Rolling.deque(big, 2);
        c.equal("M7 large prices: no arithmetic overflow in the maximum",
                "[" + top + ", " + top + "]", Arrays.toString(bigDeque.maxima()));
        c.equal("M7 large prices: minimum uses the same long values",
                "[" + (top - 2) + ", " + (top - 1) + "]",
                Arrays.toString(bigDeque.minima()));

        c.isTrue("M7 rejects k=0",
                rejects(() -> M7Rolling.brute(new long[] {1L}, 0)));
        c.isTrue("M7 rejects k=-2",
                rejects(() -> M7Rolling.deque(new long[] {1L}, -2)));
        c.isTrue("M7 rejects null prices",
                rejects(() -> M7Rolling.brute(null, 3)));
        c.isTrue("M7 rejects a zero price",
                rejects(() -> M7Rolling.deque(new long[] {0L}, 1)));
        c.isTrue("M7 rejects a negative price",
                rejects(() -> M7Rolling.brute(new long[] {-5L}, 1)));
    }

    private static void agreement(Check c) {
        long[] series = {5L, 1L, 5L, 3L, 2L, 4L, 4L, 1L};
        boolean everyK = true;
        for (int k = 1; k <= series.length + 2; k++) {
            M7Rolling.Result brute = M7Rolling.brute(series, k);
            M7Rolling.Result deque = M7Rolling.deque(series, k);
            if (!same(brute, deque)) {
                everyK = false;
            }
        }
        c.isTrue("M7 agreement: every k from 1 to n+2 matches brute force", everyK);

        Lcg rng = new Lcg(7070);
        boolean randomAgree = true;
        for (int trial = 0; trial < 300; trial++) {
            int n = rng.nextInt(0, 80);
            int k = rng.nextInt(1, 20);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 1 + rng.nextInt(1, 1000);
            }
            if (!same(M7Rolling.brute(prices, k), M7Rolling.deque(prices, k))) {
                randomAgree = false;
            }
        }
        c.isTrue("M7 agreement: 300 random series match brute force", randomAgree);
    }

    private static boolean same(M7Rolling.Result a, M7Rolling.Result b) {
        return a.count() == b.count()
                && Arrays.equals(a.maxima(), b.maxima())
                && Arrays.equals(a.minima(), b.minima());
    }

    private static void doubling(Check c) {
        int[] sizes = {1000, 2000, 4000, 8000};
        long[] bruteOps = new long[sizes.length];
        long[] dequeOps = new long[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            int k = n / 10;
            Lcg rng = new Lcg(2026);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 90 + rng.nextInt(21);
            }

            M7Rolling.Result brute = M7Rolling.brute(prices, k);
            M7Rolling.Result deque = M7Rolling.deque(prices, k);
            bruteOps[row] = brute.operations();
            dequeOps[row] = deque.operations();

            c.isTrue("M7 doubling n=" + n + ", k=" + k + ": every window agrees",
                    same(brute, deque));
            c.equal("M7 doubling n=" + n + ": brute reads (n-k+1)*k prices",
                    (long) (n - k + 1) * k, brute.operations());
            c.isTrue("M7 doubling n=" + n + ": deque stays within 8n operations",
                    deque.operations() <= 8L * n);
        }

        double[] bruteRatios = new double[sizes.length];
        double[] dequeRatios = new double[sizes.length];
        for (int row = 1; row < sizes.length; row++) {
            bruteRatios[row] = (double) bruteOps[row] / bruteOps[row - 1];
            dequeRatios[row] = (double) dequeOps[row] / dequeOps[row - 1];
        }

        System.out.println();
        System.out.println("M7: n prices, k = n/10");
        System.out.println("n      bruteOps        dequeOps        bruteRatio  dequeRatio");
        for (int row = 0; row < sizes.length; row++) {
            String bruteRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", bruteRatios[row]);
            String dequeRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", dequeRatios[row]);
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-11s %-10s",
                    sizes[row], bruteOps[row], dequeOps[row], bruteRatio, dequeRatio));
        }

        boolean bruteQuadratic = true;
        boolean dequeLinear = true;
        for (int row = 1; row < sizes.length; row++) {
            if (bruteRatios[row] < 3.8 || bruteRatios[row] > 4.2) {
                bruteQuadratic = false;
            }
            if (dequeRatios[row] < 1.7 || dequeRatios[row] > 2.3) {
                dequeLinear = false;
            }
        }
        c.isTrue("M7 experiment: brute grows quadratically when k scales (4x)", bruteQuadratic);
        c.isTrue("M7 experiment: deque grows linearly (2x)", dequeLinear);
        c.isTrue("M7 experiment: at n=8000 deque is over 50x cheaper",
                bruteOps[sizes.length - 1] > 50 * dequeOps[sizes.length - 1]);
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

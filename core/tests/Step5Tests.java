package core.tests;

import core.Check;
import core.Lcg;
import core.milestones.M2Subsets;
import core.milestones.M5Search;

import java.util.Locale;

/** Step 5 checks: Milestone 5 (binary search + search on the answer) and Milestone 2 (subset counting). */
public final class Step5Tests {
    private Step5Tests() {
    }

    public static int run() {
        System.out.println("=== Step 5: Milestone 5 search + Milestone 2 subsets ===");
        Check c = new Check(System.out, "step5-m5-m2");
        m5aGolden(c);
        m5aEdges(c);
        m5aAgreement(c);
        m5bGolden(c);
        m5bEdges(c);
        m5bAgreement(c);
        m2Golden(c);
        m2Edges(c);
        m2Agreement(c);
        m2Scaling(c);
        return c.summary();
    }

    private static void m5aGolden(Check c) {
        long[] levels = {100L, 101L, 103L, 105L};

        c.equal("M5a lowerBound 99 -> 0", 0, M5Search.lowerBound(levels, 99).index());
        c.equal("M5a lowerBound 100 -> 0", 0, M5Search.lowerBound(levels, 100).index());
        c.equal("M5a lowerBound 102 -> 2 (the 103)", 2, M5Search.lowerBound(levels, 102).index());
        c.equal("M5a lowerBound 103 -> 2", 2, M5Search.lowerBound(levels, 103).index());
        c.equal("M5a lowerBound 106 -> 4 (past end)", 4, M5Search.lowerBound(levels, 106).index());

        c.equal("M5a upperBound 99 -> 0", 0, M5Search.upperBound(levels, 99).index());
        c.equal("M5a upperBound 100 -> 1", 1, M5Search.upperBound(levels, 100).index());
        c.equal("M5a upperBound 102 -> 2", 2, M5Search.upperBound(levels, 102).index());
        c.equal("M5a upperBound 103 -> 3", 3, M5Search.upperBound(levels, 103).index());
        c.equal("M5a upperBound 105 -> 4", 4, M5Search.upperBound(levels, 105).index());

        c.equal("M5a linear lowerBound 102 -> 2", 2, M5Search.lowerBoundLinear(levels, 102).index());
        c.equal("M5a linear upperBound 103 -> 3", 3, M5Search.upperBoundLinear(levels, 103).index());

        long[] sixteen = new long[16];
        for (int i = 0; i < sixteen.length; i++) {
            sixteen[i] = i + 1;
        }
        c.equal("M5a counter: binary finds 16 in 4 comparisons",
                4, M5Search.lowerBound(sixteen, 16).operations());
        c.equal("M5a counter: linear needs 16 reads to find 16",
                16, M5Search.lowerBoundLinear(sixteen, 16).operations());
        c.equal("M5a counter: binary upperBound(16) also 4",
                4, M5Search.upperBound(sixteen, 16).operations());
    }

    private static void m5aEdges(Check c) {
        long[] empty = new long[0];
        c.equal("M5a empty: lowerBound -> 0", 0, M5Search.lowerBound(empty, 100).index());
        c.equal("M5a empty: upperBound -> 0", 0, M5Search.upperBound(empty, 100).index());
        c.equal("M5a empty: no comparisons", 0, M5Search.lowerBound(empty, 100).operations());

        long[] single = {100L};
        c.equal("M5a single: lowerBound 99 -> 0", 0, M5Search.lowerBound(single, 99).index());
        c.equal("M5a single: lowerBound 100 -> 0", 0, M5Search.lowerBound(single, 100).index());
        c.equal("M5a single: lowerBound 101 -> 1", 1, M5Search.lowerBound(single, 101).index());
        c.equal("M5a single: upperBound 100 -> 1", 1, M5Search.upperBound(single, 100).index());

        long[] duplicates = {100L, 100L, 101L, 101L, 101L, 103L};
        c.equal("M5a duplicates: lowerBound 100 -> first copy", 0,
                M5Search.lowerBound(duplicates, 100).index());
        c.equal("M5a duplicates: upperBound 100 -> 2", 2,
                M5Search.upperBound(duplicates, 100).index());
        c.equal("M5a duplicates: lowerBound 101 -> 2", 2,
                M5Search.lowerBound(duplicates, 101).index());
        c.equal("M5a duplicates: upperBound 101 -> 5", 5,
                M5Search.upperBound(duplicates, 101).index());

        c.isTrue("M5a binary rejects an unsorted array",
                rejects(() -> M5Search.lowerBound(new long[] {2L, 1L}, 1)));
    }

    private static void m5aAgreement(Check c) {
        Lcg rng = new Lcg(31337);
        boolean allAgree = true;
        for (int trial = 0; trial < 200; trial++) {
            int n = rng.nextInt(0, 50);
            long[] values = new long[n];
            for (int i = 0; i < n; i++) {
                values[i] = 1 + rng.nextInt(1, 20);
            }
            java.util.Arrays.sort(values);
            for (int q = 0; q < 10; q++) {
                long target = rng.nextInt(0, 22);
                if (M5Search.lowerBound(values, target).index()
                        != M5Search.lowerBoundLinear(values, target).index()) {
                    allAgree = false;
                }
                if (M5Search.upperBound(values, target).index()
                        != M5Search.upperBoundLinear(values, target).index()) {
                    allAgree = false;
                }
            }
        }
        c.isTrue("M5a agreement: 200 sorted arrays x 10 targets", allAgree);
    }

    private static void m5bGolden(Check c) {
        long[] prices = {100L, 101L, 103L, 105L};
        long[] quantities = {5L, 10L, 4L, 8L};
        M5Search.FillSearch search = new M5Search.FillSearch(prices, quantities);

        M5Search.FillResult brute = search.brute(101);
        M5Search.FillResult binary = search.binary(101);

        c.equal("M5b limit 101: largest quantity is 17", 17, binary.quantity());
        c.equal("M5b limit 101: cost is 1716", 1716, binary.cost());
        c.isTrue("M5b: 1716 <= 101 * 17", binary.cost() <= 101L * 17L);
        c.isTrue("M5b: 18 units cost 1819 > 101 * 18", 5L * 100L + 10L * 101L + 3L * 103L
                > 101L * 18L);

        c.equal("M5b brute agrees on quantity", brute.quantity(), binary.quantity());
        c.equal("M5b brute agrees on cost", brute.cost(), binary.cost());
        c.isTrue("M5b: binary uses fewer operations than brute",
                binary.operations() < brute.operations());
        c.note("M5b: golden brute=" + brute.operations()
                + " binary=" + binary.operations() + " operations");

        c.equal("M5b limit 100: exactly 5 units", 5, search.binary(100).quantity());
        c.equal("M5b limit 100: boundary cost 500 qualifies", 500, search.binary(100).cost());
        c.equal("M5b limit 99: nothing affordable", 0, search.binary(99).quantity());
        c.equal("M5b limit 1000: takes the whole book", 27, search.binary(1000).quantity());
        c.equal("M5b limit 1000: total cost 2762", 2762, search.binary(1000).cost());
    }

    private static void m5bEdges(Check c) {
        M5Search.FillSearch empty = new M5Search.FillSearch(new long[0], new long[0]);
        c.equal("M5b empty levels: quantity 0", 0, empty.binary(100).quantity());
        c.equal("M5b empty levels: cost 0", 0, empty.binary(100).cost());

        M5Search.FillSearch single = new M5Search.FillSearch(
                new long[] {100L}, new long[] {5L});
        c.equal("M5b single level: limit 99 gives 0", 0, single.binary(99).quantity());
        c.equal("M5b single level: limit 100 gives all 5", 5, single.binary(100).quantity());
        c.equal("M5b single level: cost 500", 500, single.binary(100).cost());
        c.equal("M5b single level: limit 101 still 5", 5, single.binary(101).quantity());

        M5Search.FillSearch huge = new M5Search.FillSearch(
                new long[] {2000000000L, 2000000001L}, new long[] {5000L, 5000L});
        M5Search.FillResult hugeResult = huge.binary(2000000000L);
        c.equal("M5b near int limit: 5000 units fit the limit", 5000, hugeResult.quantity());
        c.equal("M5b near int limit: cost 10^13", 10000000000000L, hugeResult.cost());
        c.equal("M5b near int limit: limit 3e9 takes 10000",
                10000, huge.binary(3000000000L).quantity());
        c.equal("M5b near int limit: total cost 20000000005000",
                20000000005000L, huge.binary(3000000000L).cost());

        c.isTrue("M5b rejects decreasing prices",
                rejects(() -> new M5Search.FillSearch(
                        new long[] {101L, 100L}, new long[] {1L, 1L})));
        c.isTrue("M5b rejects mismatched arrays",
                rejects(() -> new M5Search.FillSearch(
                        new long[] {100L, 101L}, new long[] {1L})));
    }

    private static void m5bAgreement(Check c) {
        Lcg rng = new Lcg(2027);
        boolean allAgree = true;
        for (int trial = 0; trial < 100; trial++) {
            int n = rng.nextInt(0, 15);
            long[] prices = new long[n];
            long[] quantities = new long[n];
            long price = 1 + rng.nextInt(1, 50);
            for (int i = 0; i < n; i++) {
                prices[i] = price;
                quantities[i] = 1 + rng.nextInt(1, 10);
                price += 1 + rng.nextInt(0, 3);
            }
            M5Search.FillSearch search = new M5Search.FillSearch(prices, quantities);
            long limit = 1 + rng.nextInt(1, (int) price + 10);
            M5Search.FillResult brute = search.brute(limit);
            M5Search.FillResult binary = search.binary(limit);
            if (brute.quantity() != binary.quantity() || brute.cost() != binary.cost()) {
                allAgree = false;
            }
        }
        c.isTrue("M5b agreement: 100 random level sets match brute force", allAgree);
    }

    private static void m2Golden(Check c) {
        long[] quantities = {4L, 3L, 2L, 5L, 6L};
        M2Subsets.Result brute = M2Subsets.brute(quantities, 9L);
        M2Subsets.Result memo = M2Subsets.memoized(quantities, 9L);

        c.equal("M2: [4,3,2,5,6] target 9 has 3 subsets", 3, brute.subsets());
        c.equal("M2 memo: also 3 subsets", 3, memo.subsets());
        c.isTrue("M2 memo: records cache hits", memo.cacheHits() > 0);
        c.isTrue("M2 memo: uses fewer operations than plain backtracking",
                memo.operations() < brute.operations());
        c.note("M2: golden brute=" + brute.operations()
                + " memo=" + memo.operations()
                + " hits=" + memo.cacheHits() + " operations");
    }

    private static void m2Edges(Check c) {
        c.equal("M2 empty, target 0: the empty subset counts once", 1,
                M2Subsets.brute(new long[0], 0L).subsets());
        c.equal("M2 empty, target 5: nothing", 0,
                M2Subsets.brute(new long[0], 5L).subsets());

        c.equal("M2 target 0: empty subset only", 1,
                M2Subsets.memoized(new long[] {4L, 3L}, 0L).subsets());
        c.equal("M2 target above total: 0", 0,
                M2Subsets.memoized(new long[] {4L, 3L}, 8L).subsets());
        c.equal("M2 target above total: no work", 0,
                M2Subsets.memoized(new long[] {4L, 3L}, 8L).operations());

        long[] one = {5L};
        c.equal("M2 single: target 5 -> 1", 1, M2Subsets.brute(one, 5L).subsets());
        c.equal("M2 single: target 4 -> 0", 0, M2Subsets.brute(one, 4L).subsets());
        c.equal("M2 single: target 6 -> 0", 0, M2Subsets.brute(one, 6L).subsets());

        long[] duplicate = {1L, 1L, 1L};
        c.equal("M2 duplicates: target 2 -> 3 choices", 3,
                M2Subsets.brute(duplicate, 2L).subsets());
        c.equal("M2 duplicates: target 1 -> 3 choices", 3,
                M2Subsets.brute(duplicate, 1L).subsets());
        c.equal("M2 duplicates: target 3 -> 1 choice", 1,
                M2Subsets.brute(duplicate, 3L).subsets());

        long[] twos = {2L, 2L, 2L};
        c.equal("M2 duplicates: three 2s, target 4 -> 3 pairs", 3,
                M2Subsets.memoized(twos, 4L).subsets());

        long[] big = {2000000000L, 3000000000L};
        c.equal("M2 long quantities: target 5e9 -> 1", 1,
                M2Subsets.memoized(big, 5000000000L).subsets());
        c.equal("M2 long quantities: target 4e9 -> 0", 0,
                M2Subsets.brute(big, 4000000000L).subsets());

        c.isTrue("M2 rejects a negative quantity",
                rejects(() -> M2Subsets.brute(new long[] {-2L}, 5L)));
        c.isTrue("M2 rejects a negative target",
                rejects(() -> M2Subsets.memoized(new long[] {2L}, -1L)));
        c.isTrue("M2 rejects null quantities",
                rejects(() -> M2Subsets.brute(null, 5L)));
    }

    private static void m2Agreement(Check c) {
        Lcg rng = new Lcg(7777);
        boolean allAgree = true;
        for (int trial = 0; trial < 200; trial++) {
            int n = rng.nextInt(0, 14);
            long[] quantities = new long[n];
            long total = 0;
            for (int i = 0; i < n; i++) {
                quantities[i] = 1 + rng.nextInt(1, 6);
                total += quantities[i];
            }
            long target = rng.nextInt(0, (int) total + 2);
            M2Subsets.Result brute = M2Subsets.brute(quantities, target);
            M2Subsets.Result memo = M2Subsets.memoized(quantities, target);
            if (brute.subsets() != memo.subsets()) {
                allAgree = false;
            }
        }
        c.isTrue("M2 agreement: 200 random sets match memoised count", allAgree);
    }

    private static void m2Scaling(Check c) {
        int[] sizes = {10, 12, 14, 16};
        long[] bruteOps = new long[sizes.length];
        long[] memoOps = new long[sizes.length];
        long[] answers = new long[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            Lcg rng = new Lcg(2026);
            long[] quantities = new long[n];
            long total = 0;
            for (int i = 0; i < n; i++) {
                quantities[i] = 1 + rng.nextInt(1, 9);
                total += quantities[i];
            }
            long target = total / 2;
            M2Subsets.Result brute = M2Subsets.brute(quantities, target);
            M2Subsets.Result memo = M2Subsets.memoized(quantities, target);
            answers[row] = brute.subsets();
            bruteOps[row] = brute.operations();
            memoOps[row] = memo.operations();
            c.equal("M2 scaling n=" + n + ": both versions agree",
                    brute.subsets(), memo.subsets());
            c.isTrue("M2 scaling n=" + n + ": memo does less work",
                    memo.operations() < brute.operations());
        }

        System.out.println();
        System.out.println("M2: target = half the total quantity");
        System.out.println("n      subsets   bruteOps        memoOps");
        for (int row = 0; row < sizes.length; row++) {
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-9d %-15d %-15d",
                    sizes[row], answers[row], bruteOps[row], memoOps[row]));
        }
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

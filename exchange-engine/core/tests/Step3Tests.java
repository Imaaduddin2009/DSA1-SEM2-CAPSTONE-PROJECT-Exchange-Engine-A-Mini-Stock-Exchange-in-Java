package core.tests;

import core.Check;
import core.Lcg;
import core.milestones.M1Duplicates;

import java.util.Locale;

/** Step 3 checks: Milestone 1 duplicates, O(1) lookup, and the doubling experiment. */
public final class Step3Tests {
    private Step3Tests() {
    }

    public static int run() {
        System.out.println("=== Step 3: Milestone 1 - duplicate ids ===");
        Check c = new Check(System.out, "step3-m1-duplicates");
        goldenExample(c);
        edgeCases(c);
        counterChecks(c);
        lookupChecks(c);
        agreementChecks(c);
        doublingExperiment(c);
        return c.summary();
    }

    private static void goldenExample(Check c) {
        int[] ids = {501, 502, 503, 502, 504, 502};
        M1Duplicates.Report brute = M1Duplicates.bruteForce(ids);
        M1Duplicates.Report counted = M1Duplicates.countArray(ids);

        c.equal("M1 brute: repeats = 2", 2, brute.repeats());
        c.equal("M1 brute: distinct = 4", 4, brute.distinct());
        c.equal("M1 brute: first repeat = 502", 502, brute.firstRepeat());

        c.equal("M1 count: repeats = 2", 2, counted.repeats());
        c.equal("M1 count: distinct = 4", 4, counted.distinct());
        c.equal("M1 count: first repeat = 502", 502, counted.firstRepeat());

        c.equal("M1: both versions agree on repeats", brute.repeats(), counted.repeats());
        c.equal("M1: both versions agree on distinct", brute.distinct(), counted.distinct());
        c.equal("M1: both versions agree on first repeat", brute.firstRepeat(), counted.firstRepeat());
    }

    private static void edgeCases(Check c) {
        M1Duplicates.Report emptyBrute = M1Duplicates.bruteForce(new int[0]);
        M1Duplicates.Report emptyCount = M1Duplicates.countArray(new int[0]);
        c.equal("empty brute: repeats 0", 0, emptyBrute.repeats());
        c.equal("empty brute: distinct 0", 0, emptyBrute.distinct());
        c.equal("empty brute: first repeat -1", -1, emptyBrute.firstRepeat());
        c.equal("empty count: repeats 0", 0, emptyCount.repeats());
        c.equal("empty count: distinct 0", 0, emptyCount.distinct());
        c.equal("empty count: first repeat -1", -1, emptyCount.firstRepeat());
        c.equal("empty: no operations", 0, emptyCount.operations());

        M1Duplicates.Report one = M1Duplicates.countArray(new int[] {77});
        c.equal("single: repeats 0", 0, one.repeats());
        c.equal("single: distinct 1", 1, one.distinct());
        c.equal("single: first repeat -1", -1, one.firstRepeat());

        int[] same = {7, 7, 7};
        M1Duplicates.Report sameBrute = M1Duplicates.bruteForce(same);
        M1Duplicates.Report sameCount = M1Duplicates.countArray(same);
        c.equal("all same brute: repeats 2", 2, sameBrute.repeats());
        c.equal("all same brute: distinct 1", 1, sameBrute.distinct());
        c.equal("all same brute: first repeat 7", 7, sameBrute.firstRepeat());
        c.equal("all same count: repeats 2", 2, sameCount.repeats());
        c.equal("all same count: distinct 1", 1, sameCount.distinct());
        c.equal("all same count: first repeat 7", 7, sameCount.firstRepeat());

        int[] different = {1, 2, 3, 4};
        M1Duplicates.Report diffBrute = M1Duplicates.bruteForce(different);
        M1Duplicates.Report diffCount = M1Duplicates.countArray(different);
        c.equal("all different brute: repeats 0", 0, diffBrute.repeats());
        c.equal("all different brute: distinct 4", 4, diffBrute.distinct());
        c.equal("all different brute: first repeat -1", -1, diffBrute.firstRepeat());
        c.equal("all different count: repeats 0", 0, diffCount.repeats());
        c.equal("all different count: distinct 4", 4, diffCount.distinct());
        c.equal("all different count: first repeat -1", -1, diffCount.firstRepeat());

        int[] secondOccurrenceFirst = {1, 2, 2, 1};
        M1Duplicates.Report order = M1Duplicates.countArray(secondOccurrenceFirst);
        c.equal("first repeat follows arrival order: 2 before 1", 2, order.firstRepeat());
        c.equal("two extra occurrences counted", 2, order.repeats());

        c.isTrue("ids must be positive (0 rejected)",
                rejects(() -> M1Duplicates.countArray(new int[] {1, 0})));
        c.isTrue("ids must be positive (-4 rejected)",
                rejects(() -> M1Duplicates.bruteForce(new int[] {-4})));
        c.isTrue("null ids rejected", rejects(() -> M1Duplicates.countArray(null)));
    }

    private static void counterChecks(Check c) {
        int[] golden = {501, 502, 503, 502, 504, 502};
        M1Duplicates.Report brute = M1Duplicates.bruteForce(golden);
        c.equal("counter: brute compares every pair 6*5/2 = 15", 15, brute.operations());

        M1Duplicates.Report counted = M1Duplicates.countArray(golden);
        // 6 visits to find maxId + 505 boxes cleared (maxId 504) + 6 ticks
        c.equal("counter: count array = 6 + 505 + 6 = 517", 517, counted.operations());

        int[] four = {3, 4, 3, 5};
        c.equal("counter: brute on 4 ids does 4*3/2 = 6 comparisons", 6,
                M1Duplicates.bruteForce(four).operations());
    }

    private static void lookupChecks(Check c) {
        int[] ids = {501, 502, 503, 502, 504, 502};
        M1Duplicates.IdIndex index = M1Duplicates.buildIndex(ids);

        c.equal("lookup: id 502 occurred 3 times", 3, index.countOf(502));
        c.equal("lookup: id 501 occurred once", 1, index.countOf(501));
        c.equal("lookup: id 999 never occurred", 0, index.countOf(999));
        c.equal("lookup: negative id is not present", 0, index.countOf(-1));
        c.isTrue("lookup: contains(504)", index.contains(504));
        c.isTrue("lookup: does not contain 900", !index.contains(900));

        long before = index.lookupCount();
        for (int i = 0; i < 1000; i++) {
            index.countOf(502);
        }
        c.equal("lookup: 1000 lookups = 1000 array accesses", 1000,
                index.lookupCount() - before);
        c.equal("lookup: unknown id after many lookups still 0", 0, index.countOf(12345));
    }

    private static void agreementChecks(Check c) {
        Lcg rng = new Lcg(4242);
        boolean allAgree = true;
        for (int trial = 0; trial < 200; trial++) {
            int n = rng.nextInt(0, 200);
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) {
                ids[i] = 1 + rng.nextInt(1, 50);
            }
            M1Duplicates.Report brute = M1Duplicates.bruteForce(ids);
            M1Duplicates.Report counted = M1Duplicates.countArray(ids);
            if (brute.repeats() != counted.repeats()
                    || brute.distinct() != counted.distinct()
                    || brute.firstRepeat() != counted.firstRepeat()) {
                allAgree = false;
            }
        }
        c.isTrue("agreement: 200 random arrays match in both versions", allAgree);
    }

    private static void doublingExperiment(Check c) {
        int[] sizes = {1000, 2000, 4000, 8000};
        long[] bruteOps = new long[sizes.length];
        long[] countOps = new long[sizes.length];
        M1Duplicates.Report[] bruteReports = new M1Duplicates.Report[sizes.length];
        M1Duplicates.Report[] countReports = new M1Duplicates.Report[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            Lcg rng = new Lcg(2026);
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) {
                ids[i] = 1 + rng.nextInt(n);
            }
            bruteReports[row] = M1Duplicates.bruteForce(ids);
            countReports[row] = M1Duplicates.countArray(ids);
            bruteOps[row] = bruteReports[row].operations();
            countOps[row] = countReports[row].operations();
        }

        double[] bruteRatios = new double[sizes.length];
        double[] countRatios = new double[sizes.length];
        for (int row = 1; row < sizes.length; row++) {
            bruteRatios[row] = (double) bruteOps[row] / bruteOps[row - 1];
            countRatios[row] = (double) countOps[row] / countOps[row - 1];
        }

        System.out.println();
        System.out.println("n      bruteOps        countOps        bruteRatio  countRatio");
        for (int row = 0; row < sizes.length; row++) {
            String bruteRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", bruteRatios[row]);
            String countRatio = row == 0 ? "-" : String.format(Locale.ROOT, "%.2f", countRatios[row]);
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-11s %-10s",
                    sizes[row], bruteOps[row], countOps[row], bruteRatio, countRatio));
        }

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            c.equal("doubling n=" + n + ": repeats agree",
                    bruteReports[row].repeats(), countReports[row].repeats());
            c.equal("doubling n=" + n + ": distinct agree",
                    bruteReports[row].distinct(), countReports[row].distinct());
            c.equal("doubling n=" + n + ": first repeat agree",
                    bruteReports[row].firstRepeat(), countReports[row].firstRepeat());
        }

        boolean bruteGrowsFourTimes = true;
        boolean countGrowsLinearly = true;
        for (int row = 1; row < sizes.length; row++) {
            if (bruteRatios[row] < 3.9 || bruteRatios[row] > 4.1) {
                bruteGrowsFourTimes = false;
            }
            if (countRatios[row] < 1.5 || countRatios[row] > 2.2) {
                countGrowsLinearly = false;
            }
        }
        c.isTrue("experiment: brute force roughly quadruples per doubling", bruteGrowsFourTimes);
        c.isTrue("experiment: count array doubles (linear, ratio near 2)", countGrowsLinearly);
        c.isTrue("experiment: at n=8000 count array is over 1000x cheaper",
                bruteOps[sizes.length - 1] > 1000 * countOps[sizes.length - 1]);
        c.note("experiment: n=8000 brute=" + bruteOps[sizes.length - 1]
                + " count=" + countOps[sizes.length - 1]
                + " ratio=" + String.format(Locale.ROOT, "%.0f",
                        (double) bruteOps[sizes.length - 1] / countOps[sizes.length - 1]));
    }

    private static boolean rejects(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        } catch (NullPointerException expected) {
            return false;
        }
    }
}

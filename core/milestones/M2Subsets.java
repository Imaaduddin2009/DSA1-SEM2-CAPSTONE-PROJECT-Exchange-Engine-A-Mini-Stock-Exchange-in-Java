package core.milestones;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Milestone 2: count subsets of waiting quantities that sum to exactly a target.
 * Plain recursion tries take/skip for every order; memoisation records each
 * (index, remaining) answer so a repeated subproblem is solved once.
 */
public final class M2Subsets {
    private M2Subsets() {
    }

    /** Number of subsets, work done, and (for the memo version) cache hits. */
    public static final class Result {
        private final long subsets;
        private final long operations;
        private final long cacheHits;

        Result(long subsets, long operations, long cacheHits) {
            this.subsets = subsets;
            this.operations = operations;
            this.cacheHits = cacheHits;
        }

        public long subsets() {
            return subsets;
        }

        public long operations() {
            return operations;
        }

        public long cacheHits() {
            return cacheHits;
        }

        @Override
        public String toString() {
            return "subsets=" + subsets + " operations=" + operations
                    + " cacheHits=" + cacheHits;
        }
    }

    /**
     * Plain backtracking: take or skip each quantity, prune when remaining < 0.
     * O(2^n) calls in the worst case, O(n) stack space.
     * Correct because every subset corresponds to exactly one take/skip path, and a path
     * is counted only when its remaining sum is exactly zero.
     */
    public static Result brute(long[] quantities, long target) {
        validate(quantities, target);
        long total = total(quantities);
        if (target > total) {
            return new Result(0, 0, 0);
        }
        Run run = new Run(quantities, null);
        run.takeSkip(0, target);
        return new Result(run.count, run.operations, 0);
    }

    /**
     * Memoised backtracking: cache the answer for (index, remaining).
     * O(n * distinct remaining values) states, each solved once.
     * Correct because the cached value is the exact count for that subproblem and depends
     * only on those two arguments, so reusing it cannot change the result.
     */
    public static Result memoized(long[] quantities, long target) {
        validate(quantities, target);
        long total = total(quantities);
        if (target > total) {
            return new Result(0, 0, 0);
        }
        List<Map<Long, Long>> memo = new ArrayList<>();
        for (int i = 0; i <= quantities.length; i++) {
            memo.add(new HashMap<Long, Long>());
        }
        Run run = new Run(quantities, memo);
        long count = run.countMemo(0, target);
        return new Result(count, run.operations, run.cacheHits);
    }

    private static final class Run {
        private final long[] quantities;
        private final List<Map<Long, Long>> memo;
        private long count;
        private long operations;
        private long cacheHits;

        Run(long[] quantities, List<Map<Long, Long>> memo) {
            this.quantities = quantities;
            this.memo = memo;
        }

        void takeSkip(int index, long remaining) {
            operations++;
            if (remaining == 0) {
                count++;
                return;
            }
            if (remaining < 0 || index == quantities.length) {
                return;
            }
            takeSkip(index + 1, remaining - quantities[index]);
            takeSkip(index + 1, remaining);
        }

        long countMemo(int index, long remaining) {
            operations++;
            if (remaining == 0) {
                return 1;
            }
            if (remaining < 0 || index == quantities.length) {
                return 0;
            }
            Map<Long, Long> row = memo.get(index);
            Long cached = row.get(remaining);
            if (cached != null) {
                cacheHits++;
                return cached;
            }
            long result = countMemo(index + 1, remaining - quantities[index])
                    + countMemo(index + 1, remaining);
            row.put(remaining, result);
            return result;
        }
    }

    private static void validate(long[] quantities, long target) {
        if (quantities == null) {
            throw new IllegalArgumentException("quantities are required");
        }
        if (target < 0) {
            throw new IllegalArgumentException("target must not be negative: " + target);
        }
        for (long quantity : quantities) {
            if (quantity <= 0) {
                throw new IllegalArgumentException("quantities must be positive: " + quantity);
            }
        }
    }

    private static long total(long[] quantities) {
        long total = 0;
        for (long quantity : quantities) {
            total += quantity;
        }
        return total;
    }
}

package core.milestones;

/**
 * Milestone 1: duplicate order ids, distinct count, first repeat, and O(1) lookup by id.
 * Both versions share the same semantics:
 *   repeats     = extra occurrences past the first (502 appearing 3 times counts as 2)
 *   distinct    = how many different ids appeared
 *   firstRepeat = first id that was already seen when it appeared again, or -1
 */
public final class M1Duplicates {
    private M1Duplicates() {
    }

    /** Result of one duplicate scan, plus the operation count that produced it. */
    public static final class Report {
        private final long repeats;
        private final long distinct;
        private final int firstRepeat;
        private final long operations;

        Report(long repeats, long distinct, int firstRepeat, long operations) {
            this.repeats = repeats;
            this.distinct = distinct;
            this.firstRepeat = firstRepeat;
            this.operations = operations;
        }

        public long repeats() {
            return repeats;
        }

        public long distinct() {
            return distinct;
        }

        public int firstRepeat() {
            return firstRepeat;
        }

        public long operations() {
            return operations;
        }

        @Override
        public String toString() {
            return "repeats=" + repeats + " distinct=" + distinct
                    + " firstRepeat=" + firstRepeat + " operations=" + operations;
        }
    }

    /**
     * Brute force: for each id, compare with every earlier id. O(n^2) time, O(1) space.
     * Correct because a repeat exists exactly when an earlier position holds the same id,
     * and every earlier position is inspected (no early exit), so the counters are exact.
     */
    public static Report bruteForce(int[] ids) {
        requirePositiveIds(ids);
        long comparisons = 0;
        long repeats = 0;
        long distinct = 0;
        int firstRepeat = -1;

        for (int i = 0; i < ids.length; i++) {
            boolean seenBefore = false;
            for (int j = 0; j < i; j++) {
                comparisons++;
                if (ids[j] == ids[i]) {
                    seenBefore = true;
                }
            }
            if (seenBefore) {
                repeats++;
                if (firstRepeat < 0) {
                    firstRepeat = ids[i];
                }
            } else {
                distinct++;
            }
        }
        return new Report(repeats, distinct, firstRepeat, comparisons);
    }

    /**
     * Counting array: one pass to find the largest id, clear one box per id, then one pass
     * to tick boxes. O(n + maxId) time and O(maxId) space.
     * Correct because occurrences[id] always equals how many times id was seen so far, so
     * the first tick that is not the first occurrence names the first repeat.
     */
    public static Report countArray(int[] ids) {
        requirePositiveIds(ids);
        if (ids.length == 0) {
            return new Report(0, 0, -1, 0);
        }

        long operations = 0;
        int maxId = 0;
        for (int id : ids) {
            operations++; // one element visit while looking for the largest id
            if (id > maxId) {
                maxId = id;
            }
        }

        int[] occurrences = new int[maxId + 1];
        operations += (long) maxId + 1; // clearing one box per id

        long repeats = 0;
        long distinct = 0;
        int firstRepeat = -1;
        for (int id : ids) {
            operations++; // one box update
            occurrences[id]++;
            if (occurrences[id] == 1) {
                distinct++;
            } else {
                repeats++;
                if (firstRepeat < 0) {
                    firstRepeat = id;
                }
            }
        }
        return new Report(repeats, distinct, firstRepeat, operations);
    }

    /**
     * Id lookup structure: occurrences[id] is the number of times id appeared.
     * Building costs O(n + maxId); each countOf/contains is one array access, O(1).
     * Correct because the array index is the id itself, so no search is needed.
     */
    public static IdIndex buildIndex(int[] ids) {
        requirePositiveIds(ids);
        int maxId = 0;
        for (int id : ids) {
            if (id > maxId) {
                maxId = id;
            }
        }
        int[] occurrences = new int[maxId + 1];
        for (int id : ids) {
            occurrences[id]++;
        }
        return new IdIndex(occurrences);
    }

    /** One array access per lookup; useful for showing O(1) in the report. */
    public static final class IdIndex {
        private final int[] occurrences;
        private long lookups;

        private IdIndex(int[] occurrences) {
            this.occurrences = occurrences;
        }

        /** Occurrences of {@code id}; 0 for unknown, negative or out-of-range ids. */
        public long countOf(int id) {
            lookups++;
            if (id < 0 || id >= occurrences.length) {
                return 0;
            }
            return occurrences[id];
        }

        public boolean contains(int id) {
            return countOf(id) > 0;
        }

        public long lookupCount() {
            return lookups;
        }
    }

    private static void requirePositiveIds(int[] ids) {
        if (ids == null) {
            throw new IllegalArgumentException("ids are required");
        }
        for (int id : ids) {
            if (id <= 0) {
                throw new IllegalArgumentException("order ids must be positive: " + id);
            }
        }
    }
}

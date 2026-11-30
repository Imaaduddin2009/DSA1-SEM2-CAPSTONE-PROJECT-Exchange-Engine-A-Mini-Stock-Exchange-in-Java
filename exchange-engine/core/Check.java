package core;

import java.io.PrintStream;

/**
 * Hand-rolled test helper: one PASS/FAIL line per check plus one summary line.
 * Nothing here is a test framework; it is just counting and printing.
 */
public final class Check {
    private final PrintStream out;
    private final String suite;
    private int passed;
    private int failed;
    private int total;

    public Check(PrintStream out, String suite) {
        this.out = out;
        this.suite = suite;
        this.passed = 0;
        this.failed = 0;
        this.total = 0;
    }

    /** Compares two whole numbers; use this overload for anything long or int. */
    public void equal(String name, long expected, long actual) {
        total++;
        if (expected == actual) {
            recordPass(name);
        } else {
            recordFail(name, "expected=" + expected + " actual=" + actual);
        }
    }

    /** Compares doubles with an absolute tolerance. */
    public void equal(String name, double expected, double actual, double tolerance) {
        total++;
        if (Math.abs(expected - actual) <= tolerance) {
            recordPass(name);
        } else {
            recordFail(name, "expected=" + expected + " actual=" + actual);
        }
    }

    /** Compares objects (String, Trade, lists...); nulls are allowed on both sides. */
    public void equal(String name, Object expected, Object actual) {
        total++;
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (same) {
            recordPass(name);
        } else {
            recordFail(name, "expected=" + expected + " actual=" + actual);
        }
    }

    /** For conditions that are not a simple equality. */
    public void isTrue(String name, boolean condition) {
        total++;
        if (condition) {
            recordPass(name);
        } else {
            recordFail(name, "condition was false");
        }
    }

    /** Prints a measurement or observation without affecting the tally. */
    public void note(String message) {
        out.println("INFO  " + message);
    }

    public int passedCount() {
        return passed;
    }

    public int failedCount() {
        return failed;
    }

    public int totalCount() {
        return total;
    }

    private void recordPass(String name) {
        passed++;
        out.println("PASS  " + name);
    }

    private void recordFail(String name, String detail) {
        failed++;
        out.println("FAIL  " + name + " | " + detail);
    }

    /** Prints the summary line and returns the number of failures (0 means all good). */
    public int summary() {
        out.println("SUMMARY " + suite + ": " + passed + " passed, "
                + failed + " failed, " + total + " total");
        return failed;
    }
}

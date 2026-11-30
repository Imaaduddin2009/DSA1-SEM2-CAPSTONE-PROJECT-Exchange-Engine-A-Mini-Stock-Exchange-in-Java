final class Check {
    private static int passed;
    private static int failed;

    static void equal(String name, long expected, long actual) {
        if (expected == actual) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL " + name + ": expected " + expected + ", got " + actual);
        }
    }

    static void that(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }

    static void report() {
        System.out.println("Checks: " + passed + " passed, " + failed + " failed");
        if (failed == 0) {
            System.out.println("ALL CHECKS PASSED");
        } else {
            System.exit(1);
        }
    }
}

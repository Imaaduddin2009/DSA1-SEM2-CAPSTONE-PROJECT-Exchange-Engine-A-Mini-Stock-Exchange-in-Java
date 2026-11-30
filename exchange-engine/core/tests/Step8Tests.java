package core.tests;

import core.Check;
import core.MeasurementHarness;

/** Step 8: one project-wide harness that prints growth tables for M1, M3, M4 and M6. */
public final class Step8Tests {
    private Step8Tests() {
    }

    public static int run() {
        System.out.println("=== Step 8: project-wide measurement harness ===");
        Check c = new Check(System.out, "step8-measurements");
        MeasurementHarness.run(c);
        return c.summary();
    }
}

package core;

import core.tests.Step1Tests;
import core.tests.Step2Tests;
import core.tests.Step3Tests;
import core.tests.Step4Tests;
import core.tests.Step5Tests;
import core.tests.Step6Tests;
import core.tests.Step7Tests;
import core.tests.Step8Tests;

/** Entry point for the whole project; every milestone's tests hang off here. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        int failed = 0;
        failed += Step1Tests.run();
        failed += Step2Tests.run();
        failed += Step3Tests.run();
        failed += Step4Tests.run();
        failed += Step5Tests.run();
        failed += Step6Tests.run();
        failed += Step7Tests.run();
        failed += Step8Tests.run();

        System.out.println();
        if (failed == 0) {
            System.out.println("ALL CHECKS PASSED");
            System.exit(0);
        } else {
            System.out.println(failed + " CHECK(S) FAILED");
            System.exit(1);
        }
    }
}

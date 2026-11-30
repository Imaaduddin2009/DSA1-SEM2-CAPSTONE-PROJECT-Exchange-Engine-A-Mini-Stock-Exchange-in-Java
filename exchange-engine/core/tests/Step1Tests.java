package core.tests;

import core.Check;
import core.Command;
import core.Lcg;
import core.Order;
import core.OrderType;
import core.Side;
import core.Trade;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Step 1 checks: the primitives, the LCG, the command generator and the Check helper itself. */
public final class Step1Tests {
    private Step1Tests() {
    }

    public static int run() {
        System.out.println("=== Step 1: project skeleton ===");
        Check c = new Check(System.out, "step1-skeleton");
        lcgChecks(c);
        commandChecks(c);
        orderChecks(c);
        tradeChecks(c);
        harnessChecks(c);
        return c.summary();
    }

    private static void lcgChecks(Check c) {
        c.equal("lcg: seed 0 first value", 1013904223L, new Lcg(0).next());
        c.equal("lcg: seed 0 first three",
                "1013904223,1196435762,3519870697", join(new Lcg(0), 3));
        c.equal("lcg: seed 42 first five",
                "1083814273,378494188,2479403867,955863294,1613448261", join(new Lcg(42), 5));
        c.equal("lcg: negative seed equals M-5", new Lcg(Lcg.M - 5).next(), new Lcg(-5).next());

        Lcg left = new Lcg(12345);
        Lcg right = new Lcg(12345);
        boolean identical = true;
        for (int i = 0; i < 50; i++) {
            if (left.next() != right.next()) {
                identical = false;
            }
        }
        c.isTrue("lcg: same seed gives the same 50 values", identical);

        Lcg other = new Lcg(54321);
        Lcg base = new Lcg(12345);
        int differences = 0;
        for (int i = 0; i < 50; i++) {
            if (base.next() != other.next()) {
                differences++;
            }
        }
        c.isTrue("lcg: different seeds diverge (50 draws)", differences == 50);

        Lcg range = new Lcg(777);
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        for (int i = 0; i < 10000; i++) {
            long value = range.next();
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        c.isTrue("lcg: 10k values stay inside [0, 2^32)", min >= 0 && max < Lcg.M);
        c.note("lcg: 10k draw range = [" + min + ", " + max + "]");

        Lcg small = new Lcg(31);
        long smallMin = Long.MAX_VALUE;
        long smallMax = Long.MIN_VALUE;
        for (int i = 0; i < 10000; i++) {
            int value = small.nextInt(90, 110);
            smallMin = Math.min(smallMin, value);
            smallMax = Math.max(smallMax, value);
        }
        c.isTrue("lcg: nextInt(90..110) stays in range", smallMin >= 90 && smallMax <= 110);
        c.note("lcg: nextInt(90..110) observed = [" + smallMin + ", " + smallMax + "]");

        Lcg qty = new Lcg(32);
        long qtyMin = Long.MAX_VALUE;
        long qtyMax = Long.MIN_VALUE;
        for (int i = 0; i < 10000; i++) {
            int value = qty.nextInt(1, 20);
            qtyMin = Math.min(qtyMin, value);
            qtyMax = Math.max(qtyMax, value);
        }
        c.isTrue("lcg: nextInt(1..20) stays in range", qtyMin >= 1 && qtyMax <= 20);

        c.isTrue("lcg: nextInt(0) is rejected", rejects(() -> new Lcg(1).nextInt(0)));
        c.isTrue("lcg: product never overflows long", Long.MAX_VALUE / Lcg.A >= Lcg.M - 1);
    }

    private static void commandChecks(Check c) {
        List<Command> commands = Lcg.randomCommands(new Lcg(2026), 1000);
        c.equal("commands: requested 1000", 1000, commands.size());

        int limits = 0;
        int markets = 0;
        int cancels = 0;
        long priceMin = Long.MAX_VALUE;
        long priceMax = Long.MIN_VALUE;
        long qtyMin = Long.MAX_VALUE;
        long qtyMax = Long.MIN_VALUE;
        for (Command command : commands) {
            if (command.kind() == Command.Kind.LIMIT) {
                limits++;
                priceMin = Math.min(priceMin, command.price());
                priceMax = Math.max(priceMax, command.price());
                qtyMin = Math.min(qtyMin, command.quantity());
                qtyMax = Math.max(qtyMax, command.quantity());
            } else if (command.kind() == Command.Kind.MARKET) {
                markets++;
                qtyMin = Math.min(qtyMin, command.quantity());
                qtyMax = Math.max(qtyMax, command.quantity());
            } else {
                cancels++;
            }
        }
        c.note("commands: mix = " + limits + " limit / " + markets + " market / " + cancels + " cancel");
        c.equal("commands: seed 2026 limit count", 705, limits);
        c.equal("commands: seed 2026 market count", 191, markets);
        c.equal("commands: seed 2026 cancel count", 104, cancels);
        c.isTrue("commands: mix is near 70/20/10",
                Math.abs(limits - 700) <= 50 && Math.abs(markets - 200) <= 50 && Math.abs(cancels - 100) <= 50);
        c.isTrue("commands: limit prices stay in 90..110", priceMin >= 90 && priceMax <= 110);
        c.isTrue("commands: quantities stay in 1..20", qtyMin >= 1 && qtyMax <= 20);

        int previousId = 0;
        int highestIssued = 0;
        boolean idsIncrease = true;
        boolean cancelsLookBack = true;
        for (Command command : commands) {
            if (command.kind() == Command.Kind.CANCEL) {
                if (command.targetId() < 1 || command.targetId() > highestIssued) {
                    cancelsLookBack = false;
                }
            } else {
                if (command.orderId() <= previousId) {
                    idsIncrease = false;
                }
                previousId = command.orderId();
                highestIssued = command.orderId();
            }
        }
        c.isTrue("commands: order ids strictly increase (gaps allowed)", idsIncrease);
        c.isTrue("commands: every cancel targets an id already issued", cancelsLookBack);
        c.equal("commands: zero commands gives an empty list", 0,
                Lcg.randomCommands(new Lcg(1), 0).size());
    }

    private static void orderChecks(Check c) {
        Order order = new Order(7, Side.BUY, OrderType.LIMIT, 100L, 10L, 3L);
        c.equal("order: starts with the full quantity", 10, order.remaining());
        c.equal("order: fill(4) takes 4", 4, order.fill(4));
        c.equal("order: fill(4) leaves 6", 6, order.remaining());
        c.equal("order: over-fill takes only the 6 left", 6, order.fill(99));
        c.isTrue("order: isFilled after over-fill", order.isFilled());
        c.equal("order: fill on an empty order takes nothing", 0, order.fill(1));

        Order market = new Order(8, Side.SELL, OrderType.MARKET, 0L, 5L, 4L);
        c.isTrue("order: market order is accepted with price 0", market.isMarket());
        c.equal("order: market order stores price 0", 0, market.price());

        c.isTrue("side: BUY.opposite() is SELL", Side.BUY.opposite() == Side.SELL);
        c.isTrue("side: SELL.opposite() is BUY", Side.SELL.opposite() == Side.BUY);

        c.isTrue("order: qty 0 is rejected",
                rejects(() -> new Order(1, Side.BUY, OrderType.LIMIT, 100, 0, 1)));
        c.isTrue("order: qty -3 is rejected",
                rejects(() -> new Order(1, Side.BUY, OrderType.LIMIT, 100, -3, 1)));
        c.isTrue("order: limit price 0 is rejected",
                rejects(() -> new Order(1, Side.BUY, OrderType.LIMIT, 0, 10, 1)));
        c.isTrue("order: id 0 is rejected",
                rejects(() -> new Order(0, Side.BUY, OrderType.LIMIT, 100, 10, 1)));
        c.isTrue("order: market order with a price is rejected",
                rejects(() -> new Order(1, Side.BUY, OrderType.MARKET, 100, 10, 1)));
    }

    private static void tradeChecks(Check c) {
        Trade big = new Trade(2, 1, 2000000L, 5000L);
        c.equal("trade: Example E value is 10000000000", 10000000000L, big.value());
        c.isTrue("trade: Example E value exceeds int range", big.value() > Integer.MAX_VALUE);
        c.equal("trade: prints as (buyId,sellId,price,qty)", "(4,2,100,5)",
                new Trade(4, 2, 100L, 5L).toString());
        c.equal("trade: equal fields compare equal",
                new Trade(4, 2, 100L, 5L), new Trade(4, 2, 100L, 5L));
        c.isTrue("trade: equal trades share a hashCode",
                new Trade(4, 2, 100L, 5L).hashCode() == new Trade(4, 2, 100L, 5L).hashCode());
    }

    private static void harnessChecks(Check c) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream capture = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        Check inner = new Check(capture, "self-test");
        inner.equal("inner pass", 1, 1);
        inner.equal("inner fail", 1, 2);
        int innerFailed = inner.summary();
        capture.flush();
        String text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);

        c.equal("check: reports the one failure", 1, innerFailed);
        c.equal("check: counts two checks", 2, inner.totalCount());
        c.equal("check: counts one pass", 1, inner.passedCount());
        c.isTrue("check: prints a PASS line", text.contains("PASS  inner pass"));
        c.isTrue("check: FAIL line shows expected and actual",
                text.contains("FAIL  inner fail | expected=1 actual=2"));
        c.isTrue("check: prints the summary line",
                text.contains("SUMMARY self-test: 1 passed, 1 failed, 2 total"));
    }

    private static String join(Lcg rng, int count) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(rng.next());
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

package core.tests;

import core.ArrayOrderHeap;
import core.BaselineBook;
import core.Book;
import core.Check;
import core.Command;
import core.HeapBook;
import core.HeapEntry;
import core.JavaOrderQueue;
import core.Lcg;
import core.OrderQueue;
import core.Side;
import core.Trade;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Step 6 checks: the hand-written array heap, HeapBook against Examples A-E,
 * lazy cancellation, a 5-seed differential test against BaselineBook, and a doubling table.
 */
public final class Step6Tests {
    private Step6Tests() {
    }

    public static int run() {
        System.out.println("=== Step 6: HeapBook (two heaps) ===");
        Check c = new Check(System.out, "step6-heapbook");
        arrayHeapChecks(c);
        examples(c);
        heapBehaviour(c);
        differential(c);
        doubling(c);
        return c.summary();
    }

    private static void arrayHeapChecks(Check c) {
        ArrayOrderHeap bids = new ArrayOrderHeap(HeapEntry.bidsFirst());
        bids.add(new HeapEntry(1, 99L, 1L));
        bids.add(new HeapEntry(2, 101L, 2L));
        bids.add(new HeapEntry(3, 100L, 3L));

        c.equal("heap: max-heap peek is 101", 101, bids.peek().price());
        c.equal("heap: size is 3", 3, bids.size());
        c.equal("heap: poll order 101, 100, 99", "[101, 100, 99]",
                "[" + bids.poll().price() + ", " + bids.poll().price()
                        + ", " + bids.poll().price() + "]");
        c.isTrue("heap: empty after three polls", bids.isEmpty());
        c.equal("heap: poll on empty is null", null, bids.poll());

        ArrayOrderHeap asks = new ArrayOrderHeap(HeapEntry.asksFirst());
        asks.add(new HeapEntry(1, 99L, 1L));
        asks.add(new HeapEntry(2, 101L, 2L));
        asks.add(new HeapEntry(3, 100L, 3L));
        c.equal("heap: min-heap peek is 99", 99, asks.peek().price());
        c.equal("heap: ask poll order 99, 100, 101", "[99, 100, 101]",
                "[" + asks.poll().price() + ", " + asks.poll().price()
                        + ", " + asks.poll().price() + "]");

        ArrayOrderHeap tie = new ArrayOrderHeap(HeapEntry.bidsFirst());
        tie.add(new HeapEntry(5, 100L, 5L));
        tie.add(new HeapEntry(2, 100L, 2L));
        c.equal("heap: equal prices favour the earlier sequence", 2, tie.peek().id());

        ArrayOrderHeap counted = new ArrayOrderHeap(HeapEntry.bidsFirst());
        counted.add(new HeapEntry(1, 99L, 1L));
        counted.add(new HeapEntry(2, 101L, 2L));
        counted.add(new HeapEntry(3, 100L, 3L));
        c.isTrue("heap: counts comparisons", counted.comparisons() > 0);
        c.isTrue("heap: counts swaps", counted.swaps() > 0);
        counted.resetCounters();
        c.equal("heap: reset clears comparisons", 0, counted.comparisons());
        c.equal("heap: reset clears swaps", 0, counted.swaps());

        JavaOrderQueue javaBids = new JavaOrderQueue(HeapEntry.bidsFirst());
        javaBids.add(new HeapEntry(1, 99L, 1L));
        javaBids.add(new HeapEntry(2, 101L, 2L));
        javaBids.add(new HeapEntry(3, 100L, 3L));
        c.equal("java queue: same poll order as the array heap", "[101, 100, 99]",
                "[" + javaBids.poll().price() + ", " + javaBids.poll().price()
                        + ", " + javaBids.poll().price() + "]");
        c.isTrue("java queue: counts comparisons through the comparator", javaBids.comparisons() > 0);
        c.equal("java queue: swaps are not observable", 0, javaBids.swaps());
        javaBids.resetCounters();
        c.equal("java queue: reset clears comparisons", 0, javaBids.comparisons());
    }

    private static void examples(Check c) {
        checkExamples(c, "baseline", () -> new BaselineBook());
        checkExamples(c, "heap-array", () -> new HeapBook());
        checkExamples(c, "heap-priority-queue",
                () -> new HeapBook(HeapBook.Backend.JAVA_PRIORITY_QUEUE));
    }

    private static void checkExamples(Check c, String label, Supplier<Book> factory) {
        exampleA(c, label, factory.get());
        exampleB(c, label, factory.get());
        exampleC(c, label, factory.get());
        exampleD(c, label, factory.get());
        exampleE(c, label, factory.get());
    }

    private static void exampleA(Check c, String label, Book book) {
        book.submitLimit(1, Side.SELL, 101L, 10L);
        book.submitLimit(2, Side.SELL, 100L, 5L);
        book.submitLimit(3, Side.SELL, 100L, 5L);
        List<Trade> trades = book.submitLimit(4, Side.BUY, 100L, 8L);

        c.equal(label + " A: trades are (4,2,100,5) then (4,3,100,3)",
                "[(4,2,100,5), (4,3,100,3)]", trades.toString());
        c.equal(label + " A: order 3 has 2 units left", 2, book.remainingOf(3));
        c.equal(label + " A: order 2 is fully filled", 0, book.remainingOf(2));
        c.equal(label + " A: order 1 keeps all 10 units", 10, book.remainingOf(1));
        c.equal(label + " A: best ask is 100", 100, book.bestAsk());
        c.equal(label + " A: best bid is -1", -1, book.bestBid());
    }

    private static void exampleB(Check c, String label, Book book) {
        book.submitLimit(1, Side.SELL, 101L, 10L);
        book.submitLimit(2, Side.SELL, 100L, 5L);
        book.submitLimit(3, Side.SELL, 100L, 5L);
        book.submitLimit(4, Side.BUY, 100L, 8L);
        List<Trade> trades = book.submitMarket(5, Side.BUY, 15L);

        c.equal(label + " B: trades are (5,3,100,2) then (5,1,101,10)",
                "[(5,3,100,2), (5,1,101,10)]", trades.toString());
        c.equal(label + " B: order 3 is gone", 0, book.remainingOf(3));
        c.equal(label + " B: order 1 is gone", 0, book.remainingOf(1));
        c.equal(label + " B: best ask is -1", -1, book.bestAsk());
        c.equal(label + " B: best bid is -1", -1, book.bestBid());
    }

    private static void exampleC(Check c, String label, Book book) {
        List<Trade> t1 = book.submitLimit(1, Side.BUY, 99L, 10L);
        List<Trade> t2 = book.submitLimit(2, Side.SELL, 101L, 10L);
        List<Trade> t3 = book.submitLimit(3, Side.BUY, 100L, 4L);

        c.equal(label + " C: buy at 99 trades nothing", 0, t1.size());
        c.equal(label + " C: sell at 101 trades nothing", 0, t2.size());
        c.equal(label + " C: buy at 100 trades nothing", 0, t3.size());
        c.equal(label + " C: best bid is 100", 100, book.bestBid());
        c.equal(label + " C: best ask is 101", 101, book.bestAsk());
        c.equal(label + " C: bid 1 still has 10", 10, book.remainingOf(1));
        c.equal(label + " C: ask 2 still has 10", 10, book.remainingOf(2));
        c.equal(label + " C: bid 3 has 4", 4, book.remainingOf(3));
    }

    private static void exampleD(Check c, String label, Book book) {
        book.submitLimit(1, Side.SELL, 50L, 10L);
        List<Trade> trades = book.submitLimit(2, Side.BUY, 50L, 4L);
        c.equal(label + " D: the only trade is (2,1,50,4)", "[(2,1,50,4)]", trades.toString());
        c.equal(label + " D: order 1 has 6 units left", 6, book.remainingOf(1));

        book.cancel(1);
        c.equal(label + " D: cancel removes the remaining 6", 0, book.remainingOf(1));
        c.equal(label + " D: ask side is empty", -1, book.bestAsk());

        List<Trade> afterCancel = book.submitMarket(3, Side.BUY, 5L);
        c.equal(label + " D: the market order finds nothing", 0, afterCancel.size());
        c.equal(label + " D: the book ends empty", -1, book.bestBid());
    }

    private static void exampleE(Check c, String label, Book book) {
        book.submitLimit(1, Side.SELL, 2000000L, 5000L);
        List<Trade> trades = book.submitLimit(2, Side.BUY, 2000000L, 5000L);

        c.equal(label + " E: one trade (2,1,2000000,5000)",
                "[(2,1,2000000,5000)]", trades.toString());
        c.equal(label + " E: trade value needs long", 10000000000L, trades.get(0).value());
        c.equal(label + " E: book is empty afterwards", -1, book.bestBid());
    }

    private static void heapBehaviour(Check c) {
        bestPriceIsTop(c);
        partialFillStaysOnTop(c);
        lazyCancel(c);
        arrivalTie(c);
        rejection(c);
    }

    private static void bestPriceIsTop(Check c) {
        HeapBook asks = new HeapBook();
        for (int i = 1; i <= 100; i++) {
            asks.submitLimit(i, Side.SELL, 100L + i, 1L);
        }
        asks.resetCounters();
        for (int i = 0; i < 100; i++) {
            asks.bestAsk();
        }
        c.equal("heap: 100 bestAsk reads use 0 heap operations", 0, asks.operations());
        c.equal("heap: best ask is still 101", 101, asks.bestAsk());

        HeapBook bids = new HeapBook();
        for (int i = 1; i <= 100; i++) {
            bids.submitLimit(i, Side.BUY, 100L + i, 1L);
        }
        bids.resetCounters();
        for (int i = 0; i < 100; i++) {
            bids.bestBid();
        }
        c.equal("heap: 100 bestBid reads use 0 heap operations", 0, bids.operations());
        c.equal("heap: best bid is still 200", 200, bids.bestBid());

        BaselineBook baseline = new BaselineBook();
        for (int i = 1; i <= 100; i++) {
            baseline.submitLimit(i, Side.SELL, 100L + i, 1L);
        }
        baseline.resetCounters();
        for (int i = 0; i < 100; i++) {
            baseline.bestAsk();
        }
        c.equal("baseline: the same 100 reads examine 10,000 orders",
                10000, baseline.examined());
    }

    private static void partialFillStaysOnTop(Check c) {
        HeapBook heap = new HeapBook();
        heap.submitLimit(1, Side.SELL, 100L, 10L);
        heap.resetCounters();

        List<Trade> first = heap.submitMarket(2, Side.BUY, 4L);
        c.equal("partial: buy 4 trades (2,1,100,4)", "[(2,1,100,4)]", first.toString());
        c.equal("partial: 6 units remain on the top ask", 6, heap.remainingOf(1));
        c.equal("partial: the ask is still stored once", 1, heap.storedAskEntries());
        c.equal("partial: best ask is unchanged", 100, heap.bestAsk());
        c.equal("partial: the fill needed no heap comparisons or swaps", 0, heap.operations());

        List<Trade> second = heap.submitMarket(3, Side.BUY, 6L);
        c.equal("partial: the next buy finishes it", "[(3,1,100,6)]", second.toString());
        c.equal("partial: ask heap is now empty", 0, heap.storedAskEntries());
        c.equal("partial: best ask is -1", -1, heap.bestAsk());
    }

    private static void lazyCancel(Check c) {
        HeapBook heap = new HeapBook();
        heap.submitLimit(1, Side.SELL, 100L, 10L);
        heap.submitLimit(2, Side.SELL, 101L, 10L);
        heap.submitLimit(3, Side.SELL, 102L, 10L);
        c.equal("lazy: three entries are stored", 3, heap.storedAskEntries());

        heap.resetCounters();
        heap.cancel(1);
        c.equal("lazy: cancel zeroes the remaining quantity", 0, heap.remainingOf(1));
        c.isTrue("lazy: cancel sets the cancelled flag", heap.isCancelled(1));
        c.equal("lazy: the entry is still physically in the heap", 3, heap.storedAskEntries());
        c.equal("lazy: cancel itself does no heap work", 0, heap.operations());

        c.equal("lazy: best ask skips the stale top", 101, heap.bestAsk());
        c.equal("lazy: the stale entry is removed on the way", 2, heap.storedAskEntries());
        c.isTrue("lazy: that cleanup is where the heap work happens", heap.operations() > 0);

        long beforeUnknown = heap.operations();
        heap.cancel(999);
        c.equal("lazy: unknown cancel changes nothing", 101, heap.bestAsk());
        c.equal("lazy: unknown cancel adds no heap work", beforeUnknown, heap.operations());

        heap.cancel(2);
        c.equal("lazy: second cancel is also just a mark", 2, heap.storedAskEntries());
        c.equal("lazy: next best ask is 102", 102, heap.bestAsk());
        c.equal("lazy: one entry remains", 1, heap.storedAskEntries());

        HeapBook partial = new HeapBook();
        partial.submitLimit(1, Side.SELL, 100L, 10L);
        partial.submitLimit(2, Side.SELL, 101L, 10L);
        partial.submitMarket(3, Side.BUY, 4L);
        partial.cancel(1);
        c.equal("lazy: cancelling a partly filled top reveals 101", 101, partial.bestAsk());
        c.equal("lazy: the rest of that order is gone", 0, partial.remainingOf(1));
    }

    private static void arrivalTie(Check c) {
        HeapBook heap = new HeapBook();
        heap.submitLimit(10, Side.SELL, 100L, 5L); // earlier arrival, larger id
        heap.submitLimit(5, Side.SELL, 100L, 5L);  // later arrival, smaller id
        c.equal("heap tie: arrival beats a smaller id", "[(20,10,100,5)]",
                heap.submitMarket(20, Side.BUY, 5L).toString());
        c.equal("heap tie: the later id stays", 5, heap.remainingOf(5));
    }

    private static void rejection(Check c) {
        HeapBook heap = new HeapBook();
        c.equal("heap reject: quantity 0 returns nothing", 0,
                heap.submitLimit(1, Side.BUY, 100L, 0L).size());
        c.equal("heap reject: price 0 returns nothing", 0,
                heap.submitLimit(2, Side.BUY, 0L, 5L).size());
        c.equal("heap reject: null side returns nothing", 0,
                heap.submitLimit(3, null, 100L, 5L).size());
        c.equal("heap reject: three malformed orders counted", 3, heap.rejectedOrders());
        c.equal("heap reject: nothing entered the heaps", 0,
                heap.storedBidEntries() + heap.storedAskEntries());
    }

    private static void differential(Check c) {
        long[] seeds = {1L, 7L, 2026L, 424242L, 999983L};
        for (long seed : seeds) {
            boolean same = differentialRun(seed, 10000);
            c.isTrue("differential seed " + seed + ": 10,000 commands match", same);
        }
    }

    private static boolean differentialRun(long seed, int count) {
        Lcg rng = new Lcg(seed);
        List<Command> commands = Lcg.randomCommands(rng, count);
        Book baseline = new BaselineBook();
        Book heapArray = new HeapBook();
        Book heapJava = new HeapBook(HeapBook.Backend.JAVA_PRIORITY_QUEUE);

        for (int i = 0; i < commands.size(); i++) {
            Command command = commands.get(i);
            List<Trade> a = apply(baseline, command);
            List<Trade> b = apply(heapArray, command);
            List<Trade> d = apply(heapJava, command);

            if (!a.equals(b) || !a.equals(d)) {
                System.out.println("MISMATCH seed=" + seed + " command #" + i + ": " + command);
                System.out.println("  baseline: " + a);
                System.out.println("  heap:     " + b);
                System.out.println("  java:     " + d);
                return false;
            }
            long expectedId = command.kind() == Command.Kind.CANCEL
                    ? command.targetId() : command.orderId();
            long ra = baseline.remainingOf((int) expectedId);
            if (ra != heapArray.remainingOf((int) expectedId)
                    || ra != heapJava.remainingOf((int) expectedId)) {
                System.out.println("STATE MISMATCH seed=" + seed + " command #" + i
                        + ": " + command + " id " + expectedId);
                System.out.println("  baseline remaining=" + ra
                        + " heap=" + heapArray.remainingOf((int) expectedId)
                        + " java=" + heapJava.remainingOf((int) expectedId));
                return false;
            }
            if (baseline.bestBid() != heapArray.bestBid()
                    || baseline.bestBid() != heapJava.bestBid()
                    || baseline.bestAsk() != heapArray.bestAsk()
                    || baseline.bestAsk() != heapJava.bestAsk()) {
                System.out.println("PRICE MISMATCH seed=" + seed + " command #" + i
                        + ": " + command);
                System.out.println("  baseline bid/ask=" + baseline.bestBid()
                        + "/" + baseline.bestAsk());
                System.out.println("  heap bid/ask=" + heapArray.bestBid()
                        + "/" + heapArray.bestAsk());
                System.out.println("  java bid/ask=" + heapJava.bestBid()
                        + "/" + heapJava.bestAsk());
                return false;
            }
        }
        return true;
    }

    private static List<Trade> apply(Book book, Command command) {
        switch (command.kind()) {
            case LIMIT:
                return book.submitLimit(command.orderId(), command.side(),
                        command.price(), command.quantity());
            case MARKET:
                return book.submitMarket(command.orderId(), command.side(), command.quantity());
            case CANCEL:
                book.cancel(command.targetId());
                return Collections.emptyList();
            default:
                throw new IllegalStateException("unknown command kind: " + command.kind());
        }
    }

    private static void doubling(Check c) {
        int[] sizes = {1000, 2000, 4000, 8000};
        long[] baselineOps = new long[sizes.length];
        long[] heapComparisons = new long[sizes.length];
        long[] heapSwaps = new long[sizes.length];
        long[] heapOps = new long[sizes.length];

        for (int row = 0; row < sizes.length; row++) {
            int n = sizes[row];
            BaselineBook baseline = new BaselineBook();
            HeapBook heap = new HeapBook();

            for (int i = 1; i <= n; i++) {
                long price = 100L + (i % 50);
                baseline.submitLimit(i, Side.BUY, price, 1L);
                heap.submitLimit(i, Side.BUY, price, 1L);
            }

            boolean agree = true;
            long best = -1;
            for (int q = 0; q < n; q++) {
                long baselineBest = baseline.bestBid();
                long heapBest = heap.bestBid();
                best = heapBest;
                if (baselineBest != heapBest) {
                    agree = false;
                }
            }
            for (int id = n; id >= 1; id--) {
                baseline.cancel(id);
                heap.cancel(id);
            }
            long end = heap.bestBid();

            baselineOps[row] = baseline.examined();
            heapComparisons[row] = heap.comparisons();
            heapSwaps[row] = heap.swaps();
            heapOps[row] = heap.operations();

            c.isTrue("doubling n=" + n + ": best bid agrees throughout", agree);
            c.equal("doubling n=" + n + ": best bid after the build is 149", 149, best);
            c.equal("doubling n=" + n + ": book ends empty", -1, end);
        }

        System.out.println();
        System.out.println("Heap doubling: build n bids, n bestBid reads, n reverse cancels, one final read");
        System.out.println(String.format(Locale.ROOT,
                "%-6s %-15s %-15s %-10s %-15s %-10s",
                "n", "baselineOps", "heapCompares", "heapSwaps", "heapOps", "speedup"));
        for (int row = 0; row < sizes.length; row++) {
            double speedup = (double) baselineOps[row] / heapOps[row];
            System.out.println(String.format(Locale.ROOT,
                    "%-6d %-15d %-15d %-10d %-15d %-10.1f",
                    sizes[row], baselineOps[row], heapComparisons[row],
                    heapSwaps[row], heapOps[row], speedup));
        }

        for (int row = 1; row < sizes.length; row++) {
            double baselineRatio = (double) baselineOps[row] / baselineOps[row - 1];
            double heapRatio = (double) heapOps[row] / heapOps[row - 1];
            c.isTrue("doubling n=" + sizes[row] + ": baseline is about 4x",
                    baselineRatio > 3.5 && baselineRatio < 4.5);
            c.isTrue("doubling n=" + sizes[row] + ": heap is about n log n",
                    heapRatio > 1.8 && heapRatio < 2.6);
        }
        c.isTrue("doubling: heap is over 20x cheaper at n=8000",
                heapOps[sizes.length - 1] * 20 < baselineOps[sizes.length - 1]);
    }
}

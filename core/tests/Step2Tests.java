package core.tests;

import core.BaselineBook;
import core.Check;
import core.Order;
import core.OrderArray;
import core.OrderType;
import core.Side;
import core.Trade;

import java.util.List;

/** Step 2 checks: the array-scanning baseline engine against Examples A-E and the edge cases. */
public final class Step2Tests {
    private Step2Tests() {
    }

    public static int run() {
        System.out.println("=== Step 2: BaselineBook (full scan) ===");
        Check c = new Check(System.out, "step2-baseline");
        exampleA(c);
        exampleB(c);
        exampleC(c);
        exampleD(c);
        exampleE(c);
        edgeCases(c);
        counterChecks(c);
        orderArrayChecks(c);
        return c.summary();
    }

    private static void exampleA(Check c) {
        BaselineBook book = bookBeforeA();
        book.resetCounters();
        List<Trade> trades = book.submitLimit(4, Side.BUY, 100L, 8L);
        long examinedDuringMatch = book.examined();

        c.equal("A: trades are (4,2,100,5) then (4,3,100,3)",
                "[(4,2,100,5), (4,3,100,3)]", trades.toString());
        c.equal("A: two asks remain", 2, book.askCount());
        c.equal("A: no bids remain", 0, book.bidCount());
        c.equal("A: order 3 has 2 units left", 2, book.restingOrder(3).remaining());
        c.equal("A: order 3 still at 100", 100, book.restingOrder(3).price());
        c.equal("A: order 2 is fully filled and gone", null, book.restingOrder(2));
        c.equal("A: order 1 keeps all 10 units", 10, book.restingOrder(1).remaining());
        c.equal("A: best ask is 100", 100, book.bestAsk());
        c.equal("A: best bid is -1", -1, book.bestBid());
        c.equal("A: the buy examined 3 + 2 = 5 orders", 5, examinedDuringMatch);
    }

    private static void exampleB(Check c) {
        BaselineBook book = bookAfterA();
        book.resetCounters();
        List<Trade> trades = book.submitMarket(5, Side.BUY, 15L);

        c.equal("B: trades are (5,3,100,2) then (5,1,101,10)",
                "[(5,3,100,2), (5,1,101,10)]", trades.toString());
        c.equal("B: ask side is empty", 0, book.askCount());
        c.equal("B: bid side is empty (market remainder did not rest)", 0, book.bidCount());
        c.equal("B: 3 units were discarded", 3, book.discardedMarketUnits());
        c.equal("B: the sweep examined 2 + 1 = 3 orders", 3, book.examined());
        c.equal("B: best ask is -1", -1, book.bestAsk());
    }

    private static void exampleC(Check c) {
        BaselineBook book = new BaselineBook();
        List<Trade> t1 = book.submitLimit(1, Side.BUY, 99L, 10L);
        List<Trade> t2 = book.submitLimit(2, Side.SELL, 101L, 10L);
        List<Trade> t3 = book.submitLimit(3, Side.BUY, 100L, 4L);

        c.equal("C: buy at 99 trades nothing", 0, t1.size());
        c.equal("C: sell at 101 does not cross 99", 0, t2.size());
        c.equal("C: buy at 100 does not cross 101", 0, t3.size());
        c.equal("C: best bid is 100", 100, book.bestBid());
        c.equal("C: best ask is 101", 101, book.bestAsk());
        c.equal("C: two bids are waiting", 2, book.bidCount());
        c.equal("C: one ask is waiting", 1, book.askCount());
    }

    private static void exampleD(Check c) {
        BaselineBook book = new BaselineBook();
        book.submitLimit(1, Side.SELL, 50L, 10L);
        List<Trade> trades = book.submitLimit(2, Side.BUY, 50L, 4L);
        c.equal("D: the only trade is (2,1,50,4)", "[(2,1,50,4)]", trades.toString());
        c.equal("D: order 1 has 6 units left after the partial fill", 6, book.restingOrder(1).remaining());

        book.cancel(1);
        c.equal("D: cancel removes the remaining 6", null, book.restingOrder(1));
        c.equal("D: ask side is now empty", 0, book.askCount());

        List<Trade> afterCancel = book.submitMarket(3, Side.BUY, 5L);
        c.equal("D: the market order finds nothing", 0, afterCancel.size());
        c.equal("D: the market order discards 5 units", 5, book.discardedMarketUnits());
        c.equal("D: the book ends empty", 0, book.bidCount() + book.askCount());
    }

    private static void exampleE(Check c) {
        BaselineBook book = new BaselineBook();
        book.submitLimit(1, Side.SELL, 2000000L, 5000L);
        List<Trade> trades = book.submitLimit(2, Side.BUY, 2000000L, 5000L);

        c.equal("E: one trade (2,1,2000000,5000)", "[(2,1,2000000,5000)]", trades.toString());
        c.equal("E: trade value needs long", 10000000000L, trades.get(0).value());
        c.equal("E: book is empty afterwards", 0, book.bidCount() + book.askCount());
    }

    private static void edgeCases(Check c) {
        BaselineBook empty = new BaselineBook();
        c.equal("edge: market buy on an empty book trades nothing", 0,
                empty.submitMarket(1, Side.BUY, 7L).size());
        c.equal("edge: market sell on an empty book trades nothing", 0,
                empty.submitMarket(2, Side.SELL, 7L).size());
        c.equal("edge: empty book best bid is -1", -1, empty.bestBid());
        c.equal("edge: empty book best ask is -1", -1, empty.bestAsk());
        c.equal("edge: empty-book market discards all 14 units", 14, empty.discardedMarketUnits());

        BaselineBook single = new BaselineBook();
        single.submitLimit(1, Side.SELL, 100L, 10L);
        c.equal("single: buy 4 takes 4", "[(2,1,100,4)]",
                single.submitLimit(2, Side.BUY, 100L, 4L).toString());
        c.equal("single: 6 units stay resting", 6, single.restingOrder(1).remaining());
        c.equal("single: market buy takes the last 6", "[(3,1,100,6)]",
                single.submitMarket(3, Side.BUY, 6L).toString());
        c.equal("single: book is empty", 0, single.askCount());

        BaselineBook tie = new BaselineBook();
        tie.submitLimit(1, Side.SELL, 100L, 5L);
        tie.submitLimit(2, Side.SELL, 100L, 5L);
        c.equal("tie: earlier ask id 1 trades first", "[(3,1,100,5)]",
                tie.submitMarket(3, Side.BUY, 5L).toString());
        c.equal("tie: id 2 is still resting with 5", 5, tie.restingOrder(2).remaining());

        BaselineBook arrival = new BaselineBook();
        arrival.submitLimit(10, Side.SELL, 100L, 5L); // earlier arrival, larger id
        arrival.submitLimit(5, Side.SELL, 100L, 5L);  // later arrival, smaller id
        c.equal("tie: arrival beats a smaller id", "[(20,10,100,5)]",
                arrival.submitMarket(20, Side.BUY, 5L).toString());
        c.equal("tie: the smaller but later id stays", 5, arrival.restingOrder(5).remaining());

        BaselineBook cancelUnknown = new BaselineBook();
        cancelUnknown.submitLimit(1, Side.SELL, 100L, 10L);
        cancelUnknown.cancel(999);
        c.equal("cancel: unknown id changes nothing", 1, cancelUnknown.askCount());
        c.equal("cancel: unknown id leaves best ask at 100", 100, cancelUnknown.bestAsk());

        BaselineBook cancelFilled = new BaselineBook();
        cancelFilled.submitLimit(1, Side.SELL, 100L, 5L);
        cancelFilled.submitMarket(2, Side.BUY, 5L);
        cancelFilled.cancel(1);
        c.equal("cancel: fully filled id is a no-op", 0, cancelFilled.askCount());

        BaselineBook reject = new BaselineBook();
        c.equal("reject: qty 0 limit returns no trades", 0,
                reject.submitLimit(1, Side.BUY, 100L, 0L).size());
        c.equal("reject: qty 0 limit is not added", 0, reject.bidCount());
        c.equal("reject: qty -2 market returns no trades", 0,
                reject.submitMarket(2, Side.SELL, -2L).size());
        c.equal("reject: qty -2 market discards nothing", 0, reject.discardedMarketUnits());
        c.equal("reject: price 0 limit returns no trades", 0,
                reject.submitLimit(3, Side.BUY, 0L, 5L).size());
        c.equal("reject: three malformed orders were counted", 3, reject.rejectedOrders());

        BaselineBook sweep = new BaselineBook();
        sweep.submitLimit(1, Side.BUY, 100L, 5L);
        sweep.submitLimit(2, Side.BUY, 101L, 5L);
        c.equal("sell limit: best bid 101 trades before 100", "[(2,3,101,5), (1,3,100,2)]",
                sweep.submitLimit(3, Side.SELL, 100L, 7L).toString());
        c.equal("sell limit: bid 1 has 3 units left", 3, sweep.restingOrder(1).remaining());
        c.equal("sell limit: sell order fully filled, nothing rests", 0, sweep.askCount());

        BaselineBook rests = new BaselineBook();
        rests.submitLimit(1, Side.SELL, 100L, 10L);
        c.equal("limit: buy at 99 does not cross the ask at 100", 0,
                rests.submitLimit(2, Side.BUY, 99L, 4L).size());
        c.equal("limit: the unfilled buy rests as a bid", 4, rests.restingOrder(2).remaining());
        c.equal("limit: best bid is 99", 99, rests.bestBid());
    }

    private static void counterChecks(Check c) {
        BaselineBook book = new BaselineBook();
        book.resetCounters();
        book.submitMarket(1, Side.BUY, 5L);
        c.equal("counter: empty-book market examines 0 orders", 0, book.examined());

        BaselineBook twoAsks = new BaselineBook();
        twoAsks.submitLimit(1, Side.SELL, 100L, 5L);
        twoAsks.submitLimit(2, Side.SELL, 101L, 5L);
        twoAsks.resetCounters();
        twoAsks.cancel(999);
        c.equal("counter: unknown cancel scans asks 0 + 2", 2, twoAsks.examined());

        twoAsks.resetCounters();
        twoAsks.bestAsk();
        c.equal("counter: bestAsk scan counts both orders", 2, twoAsks.examined());

        twoAsks.resetCounters();
        twoAsks.submitLimit(3, Side.SELL, 102L, 1L);
        c.equal("counter: resting an ask scans nothing", 0, twoAsks.examined());
    }

    private static void orderArrayChecks(Check c) {
        OrderArray array = new OrderArray();
        for (int i = 1; i <= 100; i++) {
            array.add(new Order(i, Side.BUY, OrderType.LIMIT, 100L, 1L, i));
        }
        c.equal("array: grows past the initial 8 slots", 100, array.size());
        c.equal("array: first element keeps its place", 1, array.get(0).id());
        c.equal("array: last element keeps its place", 100, array.get(99).id());

        Order removed = array.removeAt(0);
        c.equal("array: removeAt returns the removed order", 1, removed.id());
        c.equal("array: removeAt shifts the tail left", 2, array.get(0).id());
        c.equal("array: size drops after removeAt", 99, array.size());
    }

    private static BaselineBook bookBeforeA() {
        BaselineBook book = new BaselineBook();
        book.submitLimit(1, Side.SELL, 101L, 10L);
        book.submitLimit(2, Side.SELL, 100L, 5L);
        book.submitLimit(3, Side.SELL, 100L, 5L);
        return book;
    }

    private static BaselineBook bookAfterA() {
        BaselineBook book = bookBeforeA();
        book.submitLimit(4, Side.BUY, 100L, 8L);
        return book;
    }
}

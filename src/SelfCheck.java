import java.util.ArrayList;

public final class SelfCheck {
    public static void main(String[] args) {
        Co1Book book = new Co1Book();
        ArrayList<Trade> one = book.submitLimit(1, true, 100L, 10L);
        ArrayList<Trade> two = book.submitLimit(2, false, 101L, 6L);
        ArrayList<Trade> three = book.submitLimit(3, false, 100L, 4L);
        ArrayList<Trade> four = book.submitMarket(4, true, 5L);

        Check.that("first limit rests", one.isEmpty());
        Check.that("higher ask rests", two.isEmpty());
        Check.equal("limit trade count", 1, three.size());
        Check.equal("limit trade buyer", 1, three.get(0).buyId());
        Check.equal("limit trade seller", 3, three.get(0).sellId());
        Check.equal("limit trade price", 100, three.get(0).price());
        Check.equal("limit trade quantity", 4, three.get(0).quantity());
        Check.equal("market trade count", 1, four.size());
        Check.equal("market trade price", 101, four.get(0).price());
        Check.equal("market trade quantity", 5, four.get(0).quantity());
        Check.equal("best bid", 100, book.bestBid());
        Check.equal("best ask before undo", 101, book.bestAsk());
        Check.equal("resting bid quantity", 6, book.remaining(1));
        Check.equal("filled ask removed", -1, book.remaining(3));
        Check.equal("bid array length", 1, book.snapshot(true).length);
        Check.equal("ask array length before undo", 1, book.snapshot(false).length);

        int undone = book.undoLastResting();
        Check.equal("undo removed latest resting order", 2, undone);
        Check.equal("undone order gone", -1, book.remaining(2));
        Check.equal("best ask after undo", -1, book.bestAsk());
        Check.equal("ask array length after undo", 0, book.snapshot(false).length);

        Co1Book priority = new Co1Book();
        priority.submitLimit(10, true, 100L, 5L);
        priority.submitLimit(11, true, 100L, 5L);
        ArrayList<Trade> fills = priority.submitLimit(12, false, 100L, 7L);
        Check.equal("two price-time fills", 2, fills.size());
        Check.equal("earlier order filled first", 10, fills.get(0).buyId());
        Check.equal("later order filled next", 11, fills.get(1).buyId());
        Check.equal("earlier order gone", -1, priority.remaining(10));
        Check.equal("later order remains", 3, priority.remaining(11));

        Co1Book rejected = new Co1Book();
        rejected.submitLimit(1, true, 0L, 5L);
        Check.equal("bad price rejected", 1, rejected.rejectedOrders());

        TradeQueue queue = new TradeQueue();
        Check.that("queue starts empty", queue.isEmpty());
        queue.enqueue(new Trade(1, 2, 100L, 1L));
        queue.enqueue(new Trade(3, 4, 101L, 2L));
        Check.equal("queue size after enqueues", 2, queue.size());
        Check.equal("queue peek keeps front", 1, queue.peek().buyId());
        Check.equal("queue dequeue front", 1, queue.dequeue().buyId());
        Check.equal("queue dequeue second", 3, queue.dequeue().buyId());
        Check.that("queue empty after dequeues", queue.isEmpty());

        ActionStack stack = new ActionStack();
        Check.that("stack starts empty", stack.isEmpty());
        stack.push(10);
        stack.push(20);
        Check.equal("stack size after pushes", 2, stack.size());
        Check.equal("stack peek top", 20, stack.peek());
        Check.equal("stack pop top", 20, stack.pop());
        Check.equal("stack pop next", 10, stack.pop());
        Check.equal("stack pop empty", -1, stack.pop());

        Check.report();
    }
}

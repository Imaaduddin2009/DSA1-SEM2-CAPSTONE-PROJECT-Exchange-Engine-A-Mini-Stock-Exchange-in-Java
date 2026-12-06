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
        Check.equal("best ask before cancel", 101, book.bestAsk());
        Check.equal("resting bid quantity", 6, book.remaining(1));
        Check.equal("filled ask removed", -1, book.remaining(3));
        Check.equal("bid array length", 1, book.snapshot(true).length);
        Check.equal("ask array length before cancel", 1, book.snapshot(false).length);
        Check.equal("recursive bid total before cancel", 6, book.totalRemaining(true));
        Check.equal("recursive ask total before cancel", 1, book.totalRemaining(false));
        Check.equal("recursive bid count before cancel", 1, book.countOrders(true));
        Check.equal("recursive ask count before cancel", 1, book.countOrders(false));

        boolean removed = book.cancel(2);
        Check.that("cancel found the order", removed);
        Check.equal("cancelled order gone", -1, book.remaining(2));
        Check.equal("best ask after cancel", -1, book.bestAsk());
        Check.equal("ask array length after cancel", 0, book.snapshot(false).length);
        Check.equal("recursive ask total after cancel", 0, book.totalRemaining(false));
        Check.equal("recursive ask count after cancel", 0, book.countOrders(false));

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

        Co1Book empty = new Co1Book();
        Check.equal("recursive empty bid total", 0, empty.totalRemaining(true));
        Check.equal("recursive empty ask count", 0, empty.countOrders(false));

        Check.report();
    }
}

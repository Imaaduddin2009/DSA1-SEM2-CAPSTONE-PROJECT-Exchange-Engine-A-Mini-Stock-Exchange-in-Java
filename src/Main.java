import java.util.ArrayList;
import java.util.Arrays;

public final class Main {
    public static void main(String[] args) {
        Co1Book book = new Co1Book();

        printStep(1, "LIMIT 1 BUY 100 x10", book.submitLimit(1, true, 100L, 10L));
        printStep(2, "LIMIT 2 SELL 101 x6", book.submitLimit(2, false, 101L, 6L));
        printStep(3, "LIMIT 3 SELL 100 x4", book.submitLimit(3, false, 100L, 4L));
        printStep(4, "MARKET 4 BUY x5", book.submitMarket(4, true, 5L));

        book.cancel(2);
        System.out.println("5. CANCEL 2");
        System.out.println("   removed order 2");

        printBook(book);
        printPatterns(book);
    }

    private static void printStep(int number, String command, ArrayList<Trade> trades) {
        System.out.println(number + ". " + command);
        if (trades.isEmpty()) {
            System.out.println("   no trades");
            return;
        }
        for (int i = 0; i < trades.size(); i++) {
            System.out.println("   " + trades.get(i));
        }
    }

    private static void printBook(Co1Book book) {
        System.out.println();
        System.out.println("Best bid: " + price(book.bestBid()));
        System.out.println("Best ask: " + price(book.bestAsk()));
        System.out.println("Bids (buy side):");
        printLevels(book.snapshot(true));
        System.out.println("Asks (sell side):");
        printLevels(book.snapshot(false));
        System.out.println("Total resting bid qty (recursive): " + book.totalRemaining(true));
        System.out.println("Total resting ask qty (recursive): " + book.totalRemaining(false));
        System.out.println("Bid orders counted recursively: " + book.countOrders(true));
        System.out.println("Ask orders counted recursively: " + book.countOrders(false));
    }

    private static void printPatterns(Co1Book book) {
        long[] bidPrefix = book.depthPrefix(true);
        long[] askPrefix = book.depthPrefix(false);
        Order[] bidOrders = book.snapshot(true);
        Order[] askOrders = book.snapshot(false);
        int bidEnd = bidOrders.length > 0 ? 1 : 0;
        int askEnd = askOrders.length > 0 ? 1 : 0;

        System.out.println();
        System.out.println("Prefix sums (cumulative depth):");
        System.out.println("   bid prefix " + Arrays.toString(bidPrefix));
        System.out.println("   ask prefix " + Arrays.toString(askPrefix));
        System.out.println("   first bid order qty via prefix query: "
                + book.depthRange(bidPrefix, 0, bidEnd));
        System.out.println("   first bid order qty via brute force: "
                + book.depthRangeBrute(true, 0, bidEnd));

        System.out.println("Sliding window:");
        System.out.println("   max bid qty in 1 consecutive order: "
                + book.maxQuantityWindow(true, 1));
        System.out.println("   max ask qty in 1 consecutive order: "
                + book.maxQuantityWindow(false, 1));

        System.out.println("Two-pointer merged price ladder (high to low):");
        printPrices(book.mergedPrices());
    }

    private static void printPrices(long[] prices) {
        if (prices.length == 0) {
            System.out.println("   none");
            return;
        }
        for (int i = 0; i < prices.length; i++) {
            System.out.println("   " + prices[i]);
        }
    }

    private static String price(long value) {
        return value < 0 ? "none" : Long.toString(value);
    }

    private static void printLevels(Order[] levels) {
        if (levels.length == 0) {
            System.out.println("   none");
            return;
        }
        for (int i = 0; i < levels.length; i++) {
            Order order = levels[i];
            System.out.println("   price " + order.price() + ", qty "
                    + order.remaining() + ", order " + order.id());
        }
    }
}

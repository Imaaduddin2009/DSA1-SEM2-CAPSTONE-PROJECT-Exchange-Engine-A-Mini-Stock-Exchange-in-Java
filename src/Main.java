import java.util.ArrayList;

public final class Main {
    public static void main(String[] args) {
        Co1Book book = new Co1Book();

        printStep(1, "LIMIT 1 BUY 100 x10", book.submitLimit(1, true, 100L, 10L));
        printStep(2, "LIMIT 2 SELL 101 x6", book.submitLimit(2, false, 101L, 6L));
        printStep(3, "LIMIT 3 SELL 100 x4", book.submitLimit(3, false, 100L, 4L));
        printStep(4, "MARKET 4 BUY x5", book.submitMarket(4, true, 5L));

        int undone = book.undoLastResting();
        System.out.println("5. UNDO last resting order (stack pop)");
        System.out.println("   removed order " + undone);

        printBook(book);
        printTradeLog(book.tradeLog());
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

    private static void printTradeLog(TradeQueue queue) {
        System.out.println("Trade log (linked-list queue, FIFO):");
        if (queue.isEmpty()) {
            System.out.println("   none");
            return;
        }
        while (!queue.isEmpty()) {
            System.out.println("   " + queue.dequeue());
        }
    }
}

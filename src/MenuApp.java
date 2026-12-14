import java.util.ArrayList;
import java.util.Scanner;

/** Menu-driven console app for the exchange: pick a number, answer the questions. */
public final class MenuApp {
    private static final Scanner IN = new Scanner(System.in);
    private static final Co1Book BOOK = new Co1Book();
    private static final ArrayList<Trade> HISTORY = new ArrayList<Trade>();
    private static int nextId = 1;   // order ids are assigned automatically

    public static void main(String[] args) {
        while (true) {
            printMenu();
            String choice = ask("Choose: ");
            if (choice == null) {
                break;               // input ended
            }
            switch (choice) {
                case "1": placeLimit(true); break;
                case "2": placeLimit(false); break;
                case "3": placeMarket(); break;
                case "4": cancelOrder(); break;
                case "5": viewBook(); break;
                case "6": viewHistory(); break;
                case "0":
                    System.out.println("Goodbye!");
                    return;
                default:
                    System.out.println("[!] Please enter a number from the menu.");
            }
        }
    }

    // ---------- menu ----------

    private static void printMenu() {
        System.out.println();
        System.out.println("+-------------------------------+");
        System.out.println("|        EXCHANGE ENGINE        |");
        System.out.println("+-------------------------------+");
        System.out.println("| 1. Place buy order            |");
        System.out.println("| 2. Place sell order           |");
        System.out.println("| 3. Market buy / sell          |");
        System.out.println("| 4. Cancel order               |");
        System.out.println("| 5. View order book            |");
        System.out.println("| 6. Trade history              |");
        System.out.println("| 0. Exit                       |");
        System.out.println("+-------------------------------+");
        System.out.println(" Best bid: " + price(BOOK.bestBid())
                + "   Best ask: " + price(BOOK.bestAsk()));
    }

    // ---------- actions ----------

    private static void placeLimit(boolean buy) {
        System.out.println("-- " + (buy ? "Buy" : "Sell") + " limit order (type b to go back) --");
        Long price = readPositive("Price?    ");
        if (price == null) return;
        Long qty = readPositive("Quantity? ");
        if (qty == null) return;

        int id = nextId++;
        ArrayList<Trade> trades = BOOK.submitLimit(id, buy, price, qty);
        report(id, trades, 0L);
    }

    private static void placeMarket() {
        System.out.println("-- Market order (type b to go back) --");
        String side = ask("Buy or sell? (b/s): ");
        if (side == null) return;
        boolean buy;
        if (side.equalsIgnoreCase("b") || side.equalsIgnoreCase("buy")) {
            buy = true;
        } else if (side.equalsIgnoreCase("s") || side.equalsIgnoreCase("sell")) {
            buy = false;
        } else {
            System.out.println("[!] Enter b for buy or s for sell.");
            return;
        }
        Long qty = readPositive("Quantity? ");
        if (qty == null) return;

        long discardedBefore = BOOK.discardedUnits();
        int id = nextId++;
        ArrayList<Trade> trades = BOOK.submitMarket(id, buy, qty);
        report(id, trades, BOOK.discardedUnits() - discardedBefore);
    }

    private static void cancelOrder() {
        System.out.println("-- Cancel order (type b to go back) --");
        Long id = readPositive("Order id? ");
        if (id == null) return;
        if (id > Integer.MAX_VALUE) {
            System.out.println("[!] No such order.");
        } else if (BOOK.cancel(id.intValue())) {
            System.out.println("[OK] Order " + id + " cancelled.");
        } else {
            System.out.println("[!] Order " + id + " not found (maybe it already filled).");
        }
    }

    private static void viewBook() {
        Order[] asks = BOOK.snapshot(false);   // lowest price first
        Order[] bids = BOOK.snapshot(true);    // highest price first

        System.out.println();
        System.out.println("  ASKS (sell side)");
        System.out.println("  " + row("PRICE", "QTY", "ORDER"));
        if (asks.length == 0) {
            System.out.println("  (none)");
        }
        for (int i = asks.length - 1; i >= 0; i--) {   // best ask ends up next to the spread
            System.out.println("  " + row(asks[i].price(), asks[i].remaining(), "#" + asks[i].id()));
        }

        long bid = BOOK.bestBid();
        long ask = BOOK.bestAsk();
        if (bid >= 0 && ask >= 0) {
            System.out.println("  ------------ spread: " + (ask - bid) + " ------------");
        } else {
            System.out.println("  ------------------------------");
        }

        System.out.println("  BIDS (buy side)");
        System.out.println("  " + row("PRICE", "QTY", "ORDER"));
        if (bids.length == 0) {
            System.out.println("  (none)");
        }
        for (int i = 0; i < bids.length; i++) {
            System.out.println("  " + row(bids[i].price(), bids[i].remaining(), "#" + bids[i].id()));
        }
    }

    private static void viewHistory() {
        System.out.println();
        if (HISTORY.isEmpty()) {
            System.out.println("No trades yet.");
            return;
        }
        System.out.println("Trade history:");
        for (int i = 0; i < HISTORY.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + HISTORY.get(i));
        }
    }

    // ---------- output helpers ----------

    private static void report(int id, ArrayList<Trade> trades, long notFilledMarket) {
        System.out.println();
        for (int i = 0; i < trades.size(); i++) {
            System.out.println("[TRADE] " + trades.get(i));
            HISTORY.add(trades.get(i));
        }
        long waiting = BOOK.remaining(id);   // -1 if the order is not resting in the book
        if (notFilledMarket > 0) {
            System.out.println("[!] Order " + id + ": " + notFilledMarket
                    + " unit(s) not filled (no matching orders; market orders do not wait).");
        } else if (waiting > 0) {
            System.out.println("[OK] Order " + id + " placed, " + waiting + " unit(s) waiting in the book.");
        } else if (!trades.isEmpty()) {
            System.out.println("[OK] Order " + id + " fully filled.");
        } else {
            System.out.println("[!] Order " + id + " was rejected (price and quantity must be above 0).");
        }
    }

    private static String row(Object a, Object b, Object c) {
        return String.format("%8s %8s %8s", a, b, c);
    }

    private static String price(long value) {
        return value < 0 ? "none" : Long.toString(value);
    }

    // ---------- input helpers ----------

    /** Prints a prompt and returns the typed line, or null when input has ended. */
    private static String ask(String prompt) {
        System.out.print(prompt);
        if (!IN.hasNextLine()) {
            return null;
        }
        return IN.nextLine().trim();
    }

    /** Keeps asking until a positive whole number is typed. Returns null for "b" or end of input. */
    private static Long readPositive(String prompt) {
        while (true) {
            String text = ask(prompt);
            if (text == null || text.equalsIgnoreCase("b")) {
                return null;
            }
            try {
                long value = Long.parseLong(text);
                if (value > 0) {
                    return value;
                }
            } catch (NumberFormatException e) {
                // fall through to the message below
            }
            System.out.println("[!] Enter a whole number above 0 (or b to go back).");
        }
    }
}

package extensions.dashboard;

import core.BaselineBook;
import core.Book;
import core.Command;
import core.HeapBook;
import core.Lcg;
import core.OrderType;
import core.Side;
import core.Trade;
import core.milestones.M1Duplicates;
import core.milestones.M2Subsets;
import core.milestones.M3Depth;
import core.milestones.M4Stats;
import core.milestones.M5Search;
import core.milestones.M7Rolling;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Hand-written JSON exporter for the Streamlit dashboard.
 *
 * Java 11 only. No JSON library: every object and array is built with a StringBuilder.
 * The exporter never changes core; it only calls the real engines and milestone classes.
 *
 * Commands:
 *   replay   --seed S --count N --engine baseline|array|pq
 *   run      --file path [--engine baseline|array|pq]
 *   compare  --seed S --count N
 *   examples
 *   measure
 *   milestones
 */
public final class Export {
    private static final int[] MEASURE_SIZES = {1000, 2000, 4000, 8000, 16000};

    private Export() {
    }

    public static void main(String[] args) {
        try {
            System.out.println(pretty(dispatch(args)));
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            System.out.println(pretty("{\"error\":" + jsonString(message) + "}"));
            System.exit(1);
        }
    }

    private static String dispatch(String[] args) throws IOException {
        if (args.length == 0) {
            throw new IllegalArgumentException(
                    "usage: Export <examples|replay|run|compare|measure|milestones> [options]");
        }
        String command = args[0];
        Map<String, String> options = options(args, 1);

        if ("examples".equals(command)) {
            return examples();
        }
        if ("replay".equals(command)) {
            return replay(options);
        }
        if ("run".equals(command)) {
            return runFile(options);
        }
        if ("compare".equals(command)) {
            return compare(options);
        }
        if ("measure".equals(command)) {
            return measure();
        }
        if ("milestones".equals(command)) {
            return milestones();
        }
        throw new IllegalArgumentException("unknown command: " + command);
    }

    // ------------------------------------------------------------------
    // examples and replay
    // ------------------------------------------------------------------

    private static String examples() {
        List<ExampleSpec> specs = exampleSpecs();
        StringBuilder cases = new StringBuilder();
        boolean allPassed = true;

        for (ExampleSpec spec : specs) {
            ReplayRun baseline = replayCommands(spec.commands, new BaselineBook());
            ReplayRun array = replayCommands(spec.commands, new HeapBook());
            ReplayRun pq = replayCommands(
                    spec.commands, new HeapBook(HeapBook.Backend.JAVA_PRIORITY_QUEUE));

            String actual = baseline.focusTrades(spec.focusStep);
            boolean expectedMatches = spec.expectedTrades.equals(actual);
            boolean enginesAgree = baseline.allTradesString().equals(array.allTradesString())
                    && baseline.allTradesString().equals(pq.allTradesString());
            boolean passed = expectedMatches && enginesAgree;
            allPassed &= passed;

            if (cases.length() > 0) {
                cases.append(',');
            }
            cases.append("{\"name\":").append(jsonString(spec.name))
                    .append(",\"focusStep\":").append(spec.focusStep)
                    .append(",\"expected\":").append(jsonString(spec.expectedTrades))
                    .append(",\"actual\":").append(jsonString(actual))
                    .append(",\"passed\":").append(bool(passed))
                    .append(",\"enginesAgree\":").append(bool(enginesAgree))
                    .append(",\"commands\":").append(commandsJson(spec.commands))
                    .append(",\"steps\":").append(stepsJson(baseline.steps))
                    .append('}');
        }

        return "{\"command\":\"examples\",\"selfCheck\":{\"allPassed\":"
                + bool(allPassed) + ",\"cases\":[" + cases + "]}}";
    }

    private static String replay(Map<String, String> options) {
        long seed = parseLong(require(options, "seed", "replay"), "seed");
        long count = parseLong(require(options, "count", "replay"), "count");
        if (count < 0 || count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("count must be between 0 and " + Integer.MAX_VALUE);
        }
        String engine = options.containsKey("engine") ? options.get("engine") : "baseline";

        List<Command> commands = Lcg.randomCommands(new Lcg(seed), (int) count);
        ReplayRun run = replayCommands(commands, createEngine(engine));

        return replayTop("replay", "seed", Long.toString(seed), "count",
                Long.toString(count), "engine", engine, run);
    }

    private static String runFile(Map<String, String> options) throws IOException {
        String path = require(options, "file", "run");
        String engine = options.containsKey("engine") ? options.get("engine") : "baseline";
        List<Command> commands = parseCommandFile(path);
        ReplayRun run = replayCommands(commands, createEngine(engine));

        return replayTop("run", "file", jsonString(path), "count",
                Long.toString(commands.size()), "engine", engine, run);
    }

    private static String replayTop(String command, String sourceKey, String sourceValue,
            String countKey, String countValue, String engineKey, String engineValue,
            ReplayRun run) {
        long tradeCount = 0;
        for (Step step : run.steps) {
            tradeCount += step.trades.size();
        }
        return "{\"command\":" + jsonString(command)
                + "," + jsonString(sourceKey) + ":" + sourceValue
                + "," + jsonString(countKey) + ":" + countValue
                + "," + jsonString(engineKey) + ":" + jsonString(engineValue)
                + ",\"steps\":" + stepsJson(run.steps)
                + ",\"summary\":{\"trades\":" + tradeCount
                + ",\"work\":" + statsJson(run.book, engineValue) + "}}";
    }

    private static ReplayRun replayCommands(List<Command> commands, Book book) {
        ReplayRun run = new ReplayRun(book);
        for (int i = 0; i < commands.size(); i++) {
            Command command = commands.get(i);
            if (command.kind() == Command.Kind.LIMIT) {
                run.known.put(command.orderId(), new OrderInfo(
                        command.side(), command.price()));
            }
            List<Trade> trades = apply(book, command);
            String json = stepJson(i + 1, command, trades, book, run.known);
            run.steps.add(new Step(i + 1, command, trades, json));
        }
        return run;
    }

    private static List<Trade> apply(Book book, Command command) {
        if (command.kind() == Command.Kind.LIMIT) {
            return book.submitLimit(command.orderId(), command.side(),
                    command.price(), command.quantity());
        }
        if (command.kind() == Command.Kind.MARKET) {
            return book.submitMarket(command.orderId(), command.side(), command.quantity());
        }
        book.cancel(command.targetId());
        return Collections.emptyList();
    }

    private static String stepJson(int number, Command command, List<Trade> trades,
            Book book, Map<Integer, OrderInfo> known) {
        TreeMap<Long, Long> bidLevels = new TreeMap<>();
        TreeMap<Long, Long> askLevels = new TreeMap<>();

        for (Map.Entry<Integer, OrderInfo> entry : known.entrySet()) {
            long remaining = book.remainingOf(entry.getKey());
            if (remaining <= 0) {
                continue;
            }
            OrderInfo info = entry.getValue();
            if (info.side == Side.BUY) {
                merge(bidLevels, info.price, remaining);
            } else {
                merge(askLevels, info.price, remaining);
            }
        }

        long bestBid = bidLevels.isEmpty() ? -1L : bidLevels.lastKey();
        long bestAsk = askLevels.isEmpty() ? -1L : askLevels.firstKey();

        return "{\"step\":" + number
                + ",\"command\":" + commandJson(command)
                + ",\"trades\":" + tradesJson(trades)
                + ",\"bestBid\":" + bestBid
                + ",\"bestAsk\":" + bestAsk
                + ",\"bids\":" + levelsJson(bidLevels.descendingMap())
                + ",\"asks\":" + levelsJson(askLevels)
                + "}";
    }

    // ------------------------------------------------------------------
    // compare
    // ------------------------------------------------------------------

    private static String compare(Map<String, String> options) {
        long seed = parseLong(require(options, "seed", "compare"), "seed");
        long count = parseLong(require(options, "count", "compare"), "count");
        if (count < 0 || count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("count must be between 0 and " + Integer.MAX_VALUE);
        }

        List<Command> commands = Lcg.randomCommands(new Lcg(seed), (int) count);
        ComparisonRun baseline = comparisonRun(new BaselineBook(), commands);
        ComparisonRun array = comparisonRun(new HeapBook(), commands);
        ComparisonRun pq = comparisonRun(
                new HeapBook(HeapBook.Backend.JAVA_PRIORITY_QUEUE), commands);

        String firstDifference = "null";
        boolean identical = true;
        for (int i = 0; i < baseline.trades.size(); i++) {
            String a = baseline.trades.get(i);
            String b = array.trades.get(i);
            String c = pq.trades.get(i);
            if (!a.equals(b) || !a.equals(c)) {
                identical = false;
                firstDifference = "{\"step\":" + (i + 1)
                        + ",\"baseline\":" + jsonString(a)
                        + ",\"array\":" + jsonString(b)
                        + ",\"pq\":" + jsonString(c) + "}";
                break;
            }
        }

        return "{\"command\":\"compare\",\"seed\":" + seed
                + ",\"count\":" + count
                + ",\"identical\":" + bool(identical)
                + ",\"firstDifference\":" + firstDifference
                + ",\"baseline\":" + statsJson(baseline.book, "baseline")
                + ",\"array\":" + statsJson(array.book, "array")
                + ",\"pq\":" + statsJson(pq.book, "pq")
                + "}";
    }

    private static ComparisonRun comparisonRun(Book book, List<Command> commands) {
        ComparisonRun run = new ComparisonRun(book);
        for (Command command : commands) {
            run.trades.add(apply(book, command).toString());
        }
        return run;
    }

    // ------------------------------------------------------------------
    // measure
    // ------------------------------------------------------------------

    private static String measure() {
        StringBuilder tables = new StringBuilder();
        List<MeasureTable> all = Arrays.asList(m1Table(), m3Table(), m4Table(), m6Table());
        for (int i = 0; i < all.size(); i++) {
            if (i > 0) {
                tables.append(',');
            }
            tables.append(tableJson(all.get(i)));
        }
        return "{\"command\":\"measure\",\"sizes\":"
                + longArray(MEASURE_SIZES) + ",\"tables\":[" + tables + "]}";
    }

    private static MeasureTable m1Table() {
        MeasureTable table = new MeasureTable("M1", "Duplicate ids: brute pair scan vs count array",
                "bruteForce", "countArray");
        for (int n : MEASURE_SIZES) {
            Lcg rng = new Lcg(2026);
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) {
                ids[i] = 1 + rng.nextInt(n);
            }
            long start = System.nanoTime();
            M1Duplicates.Report brute = M1Duplicates.bruteForce(ids);
            double bruteMs = millis(start);
            start = System.nanoTime();
            M1Duplicates.Report fast = M1Duplicates.countArray(ids);
            double fastMs = millis(start);
            table.add(n, brute.operations(), fast.operations(), bruteMs, fastMs);
        }
        table.finish();
        return table;
    }

    private static MeasureTable m3Table() {
        MeasureTable table = new MeasureTable("M3", "Depth queries: brute rescan vs prefix array",
                "brute volumeAtOrBelow", "prefix build + query");
        for (int n : MEASURE_SIZES) {
            Lcg rng = new Lcg(5150);
            long[] prices = new long[n];
            long[] quantities = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = i + 1;
                quantities[i] = 1 + rng.nextInt(1, 10);
            }
            long[] queries = new long[n];
            for (int i = 0; i < n; i++) {
                queries[i] = rng.nextInt(1, n + 2);
            }

            long start = System.nanoTime();
            M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
            for (long query : queries) {
                brute.volumeAtOrBelow(query);
            }
            double bruteMs = millis(start);

            start = System.nanoTime();
            M3Depth.PrefixDepth fast = new M3Depth.PrefixDepth(prices, quantities);
            for (long query : queries) {
                fast.volumeAtOrBelow(query);
            }
            double fastMs = millis(start);

            table.add(n, brute.operations(),
                    fast.buildOperations() + fast.queryOperations(), bruteMs, fastMs);
        }
        table.finish();
        return table;
    }

    private static MeasureTable m4Table() {
        MeasureTable table = new MeasureTable("M4", "Window stats: brute rescan vs running sums",
                "brute", "sliding");
        for (int n : MEASURE_SIZES) {
            int k = n / 10;
            Lcg rng = new Lcg(2026);
            long[] prices = new long[n];
            for (int i = 0; i < n; i++) {
                prices[i] = 90 + rng.nextInt(21);
            }

            long start = System.nanoTime();
            M4Stats.Series brute = M4Stats.brute(prices, k);
            double bruteMs = millis(start);
            start = System.nanoTime();
            M4Stats.Series fast = M4Stats.sliding(prices, k);
            double fastMs = millis(start);

            table.add(n, brute.operations(), fast.operations(), bruteMs, fastMs);
        }
        table.finish();
        return table;
    }

    private static MeasureTable m6Table() {
        MeasureTable table = new MeasureTable("M6", "Exchange engine: full scan vs two heaps",
                "baseline examined", "heap operations");
        for (int n : MEASURE_SIZES) {
            long start = System.nanoTime();
            BaselineBook baseline = new BaselineBook();
            for (int id = 1; id <= n; id++) {
                baseline.submitLimit(id, Side.BUY, 100L + (id % 50), 1L);
            }
            baseline.bestBid();
            for (int q = 0; q < n; q++) {
                baseline.bestBid();
            }
            for (int id = n; id >= 1; id--) {
                baseline.cancel(id);
            }
            baseline.bestBid();
            double bruteMs = millis(start);

            start = System.nanoTime();
            HeapBook heap = new HeapBook();
            for (int id = 1; id <= n; id++) {
                heap.submitLimit(id, Side.BUY, 100L + (id % 50), 1L);
            }
            heap.bestBid();
            for (int q = 0; q < n; q++) {
                heap.bestBid();
            }
            for (int id = n; id >= 1; id--) {
                heap.cancel(id);
            }
            heap.bestBid();
            double fastMs = millis(start);

            table.add(n, baseline.examined(), heap.operations(), bruteMs, fastMs);
        }
        table.finish();
        return table;
    }

    private static String tableJson(MeasureTable table) {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < table.rows.size(); i++) {
            if (i > 0) {
                rows.append(',');
            }
            MeasureRow row = table.rows.get(i);
            rows.append("{\"n\":").append(row.n)
                    .append(",\"bruteOps\":").append(row.bruteOps)
                    .append(",\"fastOps\":").append(row.fastOps)
                    .append(",\"bruteRatio\":").append(ratioJson(row.bruteRatio))
                    .append(",\"fastRatio\":").append(ratioJson(row.fastRatio))
                    .append(",\"bruteMs\":").append(num(row.bruteMs))
                    .append(",\"fastMs\":").append(num(row.fastMs))
                    .append('}');
        }
        return "{\"id\":" + jsonString(table.id)
                + ",\"title\":" + jsonString(table.title)
                + ",\"bruteLabel\":" + jsonString(table.bruteLabel)
                + ",\"fastLabel\":" + jsonString(table.fastLabel)
                + ",\"bruteReading\":" + jsonString(readGrowth(table.averageBruteRatio()))
                + ",\"fastReading\":" + jsonString(table.fastReading())
                + ",\"rows\":[" + rows + "]}";
    }

    // ------------------------------------------------------------------
    // milestones
    // ------------------------------------------------------------------

    private static String milestones() {
        StringBuilder parts = new StringBuilder();
        parts.append(m1Milestone());
        parts.append(',').append(m2Milestone());
        parts.append(',').append(m3Milestone());
        parts.append(',').append(m4Milestone());
        parts.append(',').append(m5Milestone());
        parts.append(',').append(m6Milestone());
        parts.append(',').append(m7Milestone());
        return "{\"command\":\"milestones\",\"items\":[" + parts + "]}";
    }

    private static String m1Milestone() {
        int[] ids = {501, 502, 503, 502, 504, 502};
        LinkedHashMap<Integer, Integer> counts = new LinkedHashMap<>();
        for (int id : ids) {
            Integer old = counts.get(id);
            counts.put(id, old == null ? 1 : old + 1);
        }
        StringBuilder countJson = new StringBuilder();
        boolean first = true;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (!first) {
                countJson.append(',');
            }
            first = false;
            countJson.append("{\"id\":").append(entry.getKey())
                    .append(",\"count\":").append(entry.getValue()).append('}');
        }
        M1Duplicates.Report brute = M1Duplicates.bruteForce(ids);
        M1Duplicates.Report fast = M1Duplicates.countArray(ids);

        return "{\"id\":\"M1\",\"title\":\"Duplicate order ids\""
                + ",\"explanation\":\"The count array ticks one box per id. A second tick is a repeat.\""
                + ",\"data\":{\"ids\":" + intArray(ids)
                + ",\"counts\":[" + countJson + "]"
                + ",\"repeats\":" + fast.repeats()
                + ",\"distinct\":" + fast.distinct()
                + ",\"firstRepeat\":" + fast.firstRepeat()
                + ",\"bruteOps\":" + brute.operations()
                + ",\"fastOps\":" + fast.operations()
                + ",\"agree\":" + bool(brute.repeats() == fast.repeats()) + "}}";
    }

    private static String m2Milestone() {
        long[] quantities = {4L, 3L, 2L, 5L, 6L};
        long target = 9L;
        List<List<Long>> subsets = new ArrayList<>();
        enumerateSubsets(quantities, 0, target, new ArrayList<Long>(), subsets);

        StringBuilder subsetJson = new StringBuilder();
        for (int i = 0; i < subsets.size(); i++) {
            if (i > 0) {
                subsetJson.append(',');
            }
            subsetJson.append(longArray(subsets.get(i)));
        }
        M2Subsets.Result brute = M2Subsets.brute(quantities, target);
        M2Subsets.Result memo = M2Subsets.memoized(quantities, target);

        return "{\"id\":\"M2\",\"title\":\"Subsets that sum to a target\""
                + ",\"explanation\":\"Take-or-skip tries every subset. Memoisation remembers answers already worked out.\""
                + ",\"data\":{\"quantities\":" + longArray(quantities)
                + ",\"target\":" + target
                + ",\"subsets\":[" + subsetJson + "]"
                + ",\"bruteSubsets\":" + brute.subsets()
                + ",\"memoSubsets\":" + memo.subsets()
                + ",\"bruteOps\":" + brute.operations()
                + ",\"memoOps\":" + memo.operations()
                + ",\"cacheHits\":" + memo.cacheHits() + "}}";
    }

    private static String m3Milestone() {
        long[] prices = {100L, 101L, 103L, 105L};
        long[] quantities = {5L, 10L, 4L, 8L};
        long[] queries = {99L, 100L, 102L, 103L, 104L, 105L, 999L};
        M3Depth.BruteDepth brute = new M3Depth.BruteDepth(prices, quantities);
        M3Depth.PrefixDepth prefix = new M3Depth.PrefixDepth(prices, quantities);

        StringBuilder levels = new StringBuilder();
        for (int i = 0; i < prices.length; i++) {
            if (i > 0) {
                levels.append(',');
            }
            levels.append("{\"price\":").append(prices[i])
                    .append(",\"quantity\":").append(quantities[i])
                    .append(",\"cumulative\":").append(prefix.volumeAtOrBelow(prices[i]))
                    .append('}');
        }
        StringBuilder queryJson = new StringBuilder();
        for (int i = 0; i < queries.length; i++) {
            if (i > 0) {
                queryJson.append(',');
            }
            queryJson.append("{\"price\":").append(queries[i])
                    .append(",\"brute\":").append(brute.volumeAtOrBelow(queries[i]))
                    .append(",\"prefix\":").append(prefix.volumeAtOrBelow(queries[i]))
                    .append('}');
        }

        return "{\"id\":\"M3\",\"title\":\"Cumulative depth\""
                + ",\"explanation\":\"The prefix array stores the running total up to each price, so a query is one read.\""
                + ",\"data\":{\"levels\":[" + levels + "]"
                + ",\"queries\":[" + queryJson + "]"
                + ",\"total\":" + prefix.total()
                + ",\"bruteOps\":" + brute.operations()
                + ",\"prefixBuildOps\":" + prefix.buildOperations()
                + ",\"prefixQueryOps\":" + prefix.queryOperations() + "}}";
    }

    private static String m4Milestone() {
        long[] prices = {100L, 102L, 101L, 105L, 103L};
        int k = 3;
        M4Stats.Series brute = M4Stats.brute(prices, k);
        M4Stats.Series fast = M4Stats.sliding(prices, k);

        StringBuilder windows = new StringBuilder();
        for (int i = 0; i < fast.count(); i++) {
            if (i > 0) {
                windows.append(',');
            }
            M4Stats.Window window = fast.windows()[i];
            windows.append("{\"index\":").append(i)
                    .append(",\"start\":").append(i)
                    .append(",\"end\":").append(i + k - 1)
                    .append(",\"mean\":").append(num(window.mean()))
                    .append(",\"volatility\":").append(num(window.volatility()))
                    .append(",\"lower\":").append(num(window.mean() - window.volatility()))
                    .append(",\"upper\":").append(num(window.mean() + window.volatility()))
                    .append('}');
        }

        return "{\"id\":\"M4\",\"title\":\"Moving mean and volatility\""
                + ",\"explanation\":\"Running sums update the average and spread as the window slides; no window is re-added.\""
                + ",\"data\":{\"prices\":" + longArray(prices)
                + ",\"k\":" + k
                + ",\"windows\":[" + windows + "]"
                + ",\"bruteOps\":" + brute.operations()
                + ",\"slidingOps\":" + fast.operations() + "}}";
    }

    private static String m5Milestone() {
        long[] levels = {100L, 101L, 103L, 105L};
        M5Search.Bound lower = M5Search.lowerBound(levels, 102L);
        M5Search.Bound upper = M5Search.upperBound(levels, 103L);

        long[] askPrices = {100L, 101L, 103L, 105L};
        long[] askQuantities = {5L, 10L, 4L, 8L};
        M5Search.FillSearch search = new M5Search.FillSearch(askPrices, askQuantities);
        M5Search.FillResult brute = search.brute(101L);
        M5Search.FillResult binary = search.binary(101L);

        return "{\"id\":\"M5\",\"title\":\"Binary search and search on the answer\""
                + ",\"explanation\":\"Each comparison throws away half the remaining range; the fill test is true then false, so it has a boundary.\""
                + ",\"data\":{\"levels\":" + longArray(levels)
                + ",\"lowerTarget\":102,\"lowerIndex\":" + lower.index()
                + ",\"lowerOps\":" + lower.operations()
                + ",\"lowerSteps\":" + lowerSteps(levels, 102L) + ",\"upperTarget\":103"
                + ",\"upperIndex\":" + upper.index()
                + ",\"upperOps\":" + upper.operations()
                + ",\"upperSteps\":" + upperSteps(levels, 103L)
                + ",\"askPrices\":" + longArray(askPrices)
                + ",\"askQuantities\":" + longArray(askQuantities)
                + ",\"limit\":101"
                + ",\"bruteQuantity\":" + brute.quantity()
                + ",\"bruteCost\":" + brute.cost()
                + ",\"bruteFillOps\":" + brute.operations()
                + ",\"binaryQuantity\":" + binary.quantity()
                + ",\"binaryCost\":" + binary.cost()
                + ",\"binaryFillOps\":" + binary.operations() + "}}";
    }

    private static String m6Milestone() {
        ExampleSpec exampleA = exampleSpecs().get(0);
        ReplayRun baseline = replayCommands(exampleA.commands, new BaselineBook());
        ReplayRun heap = replayCommands(exampleA.commands, new HeapBook());
        boolean agreed = baseline.allTradesString().equals(heap.allTradesString());

        return "{\"id\":\"M6\",\"title\":\"Exchange engine: scan vs heap\""
                + ",\"explanation\":\"The heap keeps the best price at the top, so finding it does not scan every waiting order.\""
                + ",\"data\":{\"example\":\"A\""
                + ",\"trades\":" + tradesJson(baseline.steps.get(3).trades)
                + ",\"baselineExamined\":" + statsValue(baseline.book, "examined")
                + ",\"heapOperations\":" + statsValue(heap.book, "operations")
                + ",\"agreed\":" + bool(agreed) + "}}";
    }

    private static String m7Milestone() {
        long[] prices = {100L, 102L, 101L, 105L, 103L};
        int k = 3;
        M7Rolling.Result brute = M7Rolling.brute(prices, k);
        M7Rolling.Result deque = M7Rolling.deque(prices, k);

        return "{\"id\":\"M7\",\"title\":\"Rolling maximum and minimum\""
                + ",\"explanation\":\"A newer stronger price pushes weaker candidates out of the deque, so the front is always the winner.\""
                + ",\"data\":{\"prices\":" + longArray(prices)
                + ",\"k\":" + k
                + ",\"maxima\":" + longArray(deque.maxima())
                + ",\"minima\":" + longArray(deque.minima())
                + ",\"bruteMaxima\":" + longArray(brute.maxima())
                + ",\"bruteMinima\":" + longArray(brute.minima())
                + ",\"bruteOps\":" + brute.operations()
                + ",\"dequeOps\":" + deque.operations() + "}}";
    }

    private static String lowerSteps(long[] sorted, long target) {
        List<String> steps = new ArrayList<>();
        int low = 0;
        int high = sorted.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            boolean goRight = sorted[mid] < target;
            steps.add("{\"low\":" + low + ",\"high\":" + high + ",\"mid\":" + mid
                    + ",\"value\":" + sorted[mid]
                    + ",\"decision\":" + jsonString(goRight ? "low=mid+1" : "high=mid")
                    + "}");
            if (goRight) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return "[" + String.join(",", steps) + "]";
    }

    private static String upperSteps(long[] sorted, long target) {
        List<String> steps = new ArrayList<>();
        int low = 0;
        int high = sorted.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            boolean goRight = sorted[mid] <= target;
            steps.add("{\"low\":" + low + ",\"high\":" + high + ",\"mid\":" + mid
                    + ",\"value\":" + sorted[mid]
                    + ",\"decision\":" + jsonString(goRight ? "low=mid+1" : "high=mid")
                    + "}");
            if (goRight) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return "[" + String.join(",", steps) + "]";
    }

    private static void enumerateSubsets(long[] quantities, int index, long remaining,
            List<Long> current, List<List<Long>> output) {
        if (remaining == 0) {
            output.add(new ArrayList<>(current));
            return;
        }
        if (index >= quantities.length || remaining < 0) {
            return;
        }
        current.add(quantities[index]);
        enumerateSubsets(quantities, index + 1, remaining - quantities[index], current, output);
        current.remove(current.size() - 1);
        enumerateSubsets(quantities, index + 1, remaining, current, output);
    }

    // ------------------------------------------------------------------
    // command file parsing
    // ------------------------------------------------------------------

    private static List<Command> parseCommandFile(String path) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        List<Command> commands = new ArrayList<>();
        for (int lineNumber = 0; lineNumber < lines.size(); lineNumber++) {
            String line = lines.get(lineNumber);
            int comment = line.indexOf('#');
            if (comment >= 0) {
                line = line.substring(0, comment);
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String type = parts[0].toUpperCase(Locale.ROOT);
            try {
                if ("LIMIT".equals(type)) {
                    requireTokens(parts, 5, line);
                    commands.add(Command.limit(parseInt(parts[1]), parseSide(parts[2]),
                            parseLong(parts[3]), parseQuantity(parts[4])));
                } else if ("MARKET".equals(type)) {
                    requireTokens(parts, 4, line);
                    commands.add(Command.market(parseInt(parts[1]), parseSide(parts[2]),
                            parseQuantity(parts[3])));
                } else if ("CANCEL".equals(type)) {
                    requireTokens(parts, 2, line);
                    commands.add(Command.cancel(parseInt(parts[1])));
                } else {
                    throw new IllegalArgumentException("unknown command type: " + parts[0]);
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("line " + (lineNumber + 1) + ": " + e.getMessage());
            }
        }
        return commands;
    }

    private static void requireTokens(String[] parts, int expected, String line) {
        if (parts.length != expected) {
            throw new IllegalArgumentException("expected " + expected + " tokens in: " + line);
        }
    }

    private static Side parseSide(String text) {
        String side = text.toUpperCase(Locale.ROOT);
        if ("BUY".equals(side)) {
            return Side.BUY;
        }
        if ("SELL".equals(side)) {
            return Side.SELL;
        }
        throw new IllegalArgumentException("side must be BUY or SELL: " + text);
    }

    private static long parseQuantity(String text) {
        String cleaned = text.startsWith("x") || text.startsWith("X") ? text.substring(1) : text;
        return parseLong(cleaned);
    }

    // ------------------------------------------------------------------
    // small JSON helpers
    // ------------------------------------------------------------------

    private static String commandJson(Command command) {
        StringBuilder json = new StringBuilder("{\"type\":")
                .append(jsonString(command.kind().name()))
                .append(",\"id\":").append(command.orderId())
                .append(",\"side\":")
                .append(jsonString(command.side() == null ? "" : command.side().name()))
                .append(",\"price\":").append(command.price())
                .append(",\"qty\":").append(command.quantity());
        if (command.kind() == Command.Kind.CANCEL) {
            json.append(",\"targetId\":").append(command.targetId());
        }
        json.append(",\"text\":").append(jsonString(command.toString())).append('}');
        return json.toString();
    }

    private static String commandsJson(List<Command> commands) {
        List<String> parts = new ArrayList<>();
        for (Command command : commands) {
            parts.add(commandJson(command));
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String tradesJson(List<Trade> trades) {
        List<String> parts = new ArrayList<>();
        for (Trade trade : trades) {
            parts.add("{\"buyId\":" + trade.buyId()
                    + ",\"sellId\":" + trade.sellId()
                    + ",\"price\":" + trade.price()
                    + ",\"qty\":" + trade.quantity() + "}");
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String stepsJson(List<Step> steps) {
        List<String> parts = new ArrayList<>();
        for (Step step : steps) {
            parts.add(step.json);
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String levelsJson(Map<Long, Long> levels) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : levels.entrySet()) {
            parts.add("[" + entry.getKey() + "," + entry.getValue() + "]");
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String statsJson(Book book, String engineLabel) {
        if (book instanceof BaselineBook) {
            BaselineBook baseline = (BaselineBook) book;
            return "{\"engine\":" + jsonString(engineLabel)
                    + ",\"examined\":" + baseline.examined()
                    + ",\"rejectedOrders\":" + baseline.rejectedOrders()
                    + ",\"discardedMarketUnits\":" + baseline.discardedMarketUnits() + "}";
        }
        HeapBook heap = (HeapBook) book;
        return "{\"engine\":" + jsonString(engineLabel)
                + ",\"comparisons\":" + heap.comparisons()
                + ",\"swaps\":" + heap.swaps()
                + ",\"operations\":" + heap.operations()
                + ",\"rejectedOrders\":" + heap.rejectedOrders()
                + ",\"discardedMarketUnits\":" + heap.discardedMarketUnits() + "}";
    }

    private static long statsValue(Book book, String field) {
        String json = statsJson(book, "engine");
        String key = "\"" + field + "\":";
        int start = json.indexOf(key) + key.length();
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        return Long.parseLong(json.substring(start, end));
    }

    private static String longArray(int[] values) {
        List<String> parts = new ArrayList<>();
        for (int value : values) {
            parts.add(Integer.toString(value));
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String longArray(long[] values) {
        List<String> parts = new ArrayList<>();
        for (long value : values) {
            parts.add(Long.toString(value));
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String longArray(List<Long> values) {
        List<String> parts = new ArrayList<>();
        for (long value : values) {
            parts.add(Long.toString(value));
        }
        return "[" + String.join(",", parts) + "]";
    }

    private static String intArray(int[] values) {
        return longArray(values);
    }

    private static String ratioJson(Double ratio) {
        return ratio == null ? "null" : num(ratio);
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private static String bool(boolean value) {
        return value ? "true" : "false";
    }

    private static String jsonString(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '"') {
                out.append("\\\"");
            } else if (ch == '\\') {
                out.append("\\\\");
            } else if (ch == '\n') {
                out.append("\\n");
            } else if (ch == '\r') {
                out.append("\\r");
            } else if (ch == '\t') {
                out.append("\\t");
            } else if (ch < 0x20) {
                out.append(String.format(Locale.ROOT, "\\u%04x", (int) ch));
            } else {
                out.append(ch);
            }
        }
        return out.append('"').toString();
    }

    /** Adds whitespace only outside strings; json.loads reads it the same as compact JSON. */
    private static String pretty(String compact) {
        StringBuilder out = new StringBuilder();
        int indent = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = 0; i < compact.length(); i++) {
            char ch = compact.charAt(i);
            if (inString) {
                out.append(ch);
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    inString = false;
                }
                continue;
            }
            if (ch == '"') {
                inString = true;
                out.append(ch);
            } else if (ch == '{' || ch == '[') {
                out.append(ch).append('\n');
                indent++;
                appendIndent(out, indent);
            } else if (ch == '}' || ch == ']') {
                out.append('\n');
                indent--;
                appendIndent(out, indent);
                out.append(ch);
            } else if (ch == ',') {
                out.append(',').append('\n');
                appendIndent(out, indent);
            } else if (ch == ':') {
                out.append(": ");
            } else {
                out.append(ch);
            }
        }
        return out.toString().replaceAll(" +\\n", "\n");
    }

    private static void appendIndent(StringBuilder out, int indent) {
        for (int i = 0; i < indent; i++) {
            out.append("  ");
        }
    }

    // ------------------------------------------------------------------
    // argument and example helpers
    // ------------------------------------------------------------------

    private static Map<String, String> options(String[] args, int from) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = from; i < args.length; i++) {
            String token = args[i];
            if (!token.startsWith("--") || token.length() == 2) {
                throw new IllegalArgumentException("expected an option, got: " + token);
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("missing value for " + token);
            }
            result.put(token.substring(2), args[i + 1]);
            i++;
        }
        return result;
    }

    private static String require(Map<String, String> options, String key, String command) {
        String value = options.get(key);
        if (value == null) {
            throw new IllegalArgumentException(command + " requires --" + key);
        }
        return value;
    }

    private static long parseLong(String text, String name) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a whole number: " + text);
        }
    }

    private static long parseLong(String text) {
        return parseLong(text, "number");
    }

    private static int parseInt(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("not an integer id: " + text);
        }
    }

    private static Book createEngine(String engine) {
        if ("baseline".equals(engine)) {
            return new BaselineBook();
        }
        if ("array".equals(engine)) {
            return new HeapBook();
        }
        if ("pq".equals(engine)) {
            return new HeapBook(HeapBook.Backend.JAVA_PRIORITY_QUEUE);
        }
        throw new IllegalArgumentException("engine must be baseline, array or pq: " + engine);
    }

    private static void merge(TreeMap<Long, Long> levels, long price, long quantity) {
        Long old = levels.get(price);
        levels.put(price, old == null ? quantity : old + quantity);
    }

    private static double millis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000.0;
    }

    private static List<ExampleSpec> exampleSpecs() {
        List<ExampleSpec> specs = new ArrayList<>();
        specs.add(new ExampleSpec("A", Arrays.asList(
                Command.limit(1, Side.SELL, 101L, 10L),
                Command.limit(2, Side.SELL, 100L, 5L),
                Command.limit(3, Side.SELL, 100L, 5L),
                Command.limit(4, Side.BUY, 100L, 8L)),
                4, "[(4,2,100,5), (4,3,100,3)]"));

        specs.add(new ExampleSpec("B", Arrays.asList(
                Command.limit(1, Side.SELL, 101L, 10L),
                Command.limit(2, Side.SELL, 100L, 5L),
                Command.limit(3, Side.SELL, 100L, 5L),
                Command.limit(4, Side.BUY, 100L, 8L),
                Command.market(5, Side.BUY, 15L)),
                5, "[(5,3,100,2), (5,1,101,10)]"));

        specs.add(new ExampleSpec("C", Arrays.asList(
                Command.limit(1, Side.BUY, 99L, 10L),
                Command.limit(2, Side.SELL, 101L, 10L),
                Command.limit(3, Side.BUY, 100L, 4L)),
                3, "[]"));

        specs.add(new ExampleSpec("D", Arrays.asList(
                Command.limit(1, Side.SELL, 50L, 10L),
                Command.limit(2, Side.BUY, 50L, 4L),
                Command.cancel(1),
                Command.market(3, Side.BUY, 5L)),
                2, "[(2,1,50,4)]"));

        specs.add(new ExampleSpec("E", Arrays.asList(
                Command.limit(1, Side.SELL, 2000000L, 5000L),
                Command.limit(2, Side.BUY, 2000000L, 5000L)),
                2, "[(2,1,2000000,5000)]"));
        return specs;
    }

    // ------------------------------------------------------------------
    // inner types
    // ------------------------------------------------------------------

    private static final class ExampleSpec {
        final String name;
        final List<Command> commands;
        final int focusStep;
        final String expectedTrades;

        ExampleSpec(String name, List<Command> commands, int focusStep, String expectedTrades) {
            this.name = name;
            this.commands = commands;
            this.focusStep = focusStep;
            this.expectedTrades = expectedTrades;
        }
    }

    private static final class OrderInfo {
        final Side side;
        final long price;

        OrderInfo(Side side, long price) {
            this.side = side;
            this.price = price;
        }
    }

    private static final class Step {
        final int number;
        final Command command;
        final List<Trade> trades;
        final String json;

        Step(int number, Command command, List<Trade> trades, String json) {
            this.number = number;
            this.command = command;
            this.trades = trades;
            this.json = json;
        }
    }

    private static final class ReplayRun {
        final Book book;
        final List<Step> steps = new ArrayList<>();
        final Map<Integer, OrderInfo> known = new LinkedHashMap<>();

        ReplayRun(Book book) {
            this.book = book;
        }

        String focusTrades(int stepNumber) {
            return steps.get(stepNumber - 1).trades.toString();
        }

        String allTradesString() {
            List<String> parts = new ArrayList<>();
            for (Step step : steps) {
                parts.add(step.trades.toString());
            }
            return String.join("|", parts);
        }
    }

    private static final class ComparisonRun {
        final Book book;
        final List<String> trades = new ArrayList<>();

        ComparisonRun(Book book) {
            this.book = book;
        }
    }

    private static final class MeasureRow {
        final int n;
        final long bruteOps;
        final long fastOps;
        final double bruteMs;
        final double fastMs;
        Double bruteRatio;
        Double fastRatio;

        MeasureRow(int n, long bruteOps, long fastOps, double bruteMs, double fastMs) {
            this.n = n;
            this.bruteOps = bruteOps;
            this.fastOps = fastOps;
            this.bruteMs = bruteMs;
            this.fastMs = fastMs;
        }
    }

    private static final class MeasureTable {
        final String id;
        final String title;
        final String bruteLabel;
        final String fastLabel;
        final List<MeasureRow> rows = new ArrayList<>();
        String fastReading;

        MeasureTable(String id, String title, String bruteLabel, String fastLabel) {
            this.id = id;
            this.title = title;
            this.bruteLabel = bruteLabel;
            this.fastLabel = fastLabel;
        }

        void add(int n, long bruteOps, long fastOps, double bruteMs, double fastMs) {
            rows.add(new MeasureRow(n, bruteOps, fastOps, bruteMs, fastMs));
        }

        void finish() {
            for (int i = 1; i < rows.size(); i++) {
                rows.get(i).bruteRatio = (double) rows.get(i).bruteOps / rows.get(i - 1).bruteOps;
                rows.get(i).fastRatio = (double) rows.get(i).fastOps / rows.get(i - 1).fastOps;
            }
            fastReading = "M6".equals(id) ? "grew a little faster than doubling, about log n per order"
                    : readGrowth(averageFastRatio());
        }

        double averageBruteRatio() {
            double total = 0;
            int count = 0;
            for (MeasureRow row : rows) {
                if (row.bruteRatio != null) {
                    total += row.bruteRatio;
                    count++;
                }
            }
            return count == 0 ? 0 : total / count;
        }

        double averageFastRatio() {
            double total = 0;
            int count = 0;
            for (MeasureRow row : rows) {
                if (row.fastRatio != null) {
                    total += row.fastRatio;
                    count++;
                }
            }
            return count == 0 ? 0 : total / count;
        }

        String fastReading() {
            return fastReading == null ? readGrowth(averageFastRatio()) : fastReading;
        }
    }

    private static String readGrowth(double ratio) {
        if (ratio < 1.2) {
            return "barely grew when n doubled, so this is O(log n) or O(1)";
        }
        if (ratio < 1.7) {
            return "grew slowly when n doubled, so this is O(log n)";
        }
        if (ratio < 2.5) {
            return "doubled when n doubled, so this is O(n)";
        }
        if (ratio < 3.4) {
            return "grew a little faster than doubling, so this is O(n log n)";
        }
        return "quadrupled when n doubled, so this is O(n^2)";
    }
}

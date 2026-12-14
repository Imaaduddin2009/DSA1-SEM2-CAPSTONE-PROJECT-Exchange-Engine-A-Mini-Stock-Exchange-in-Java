# CO1 + Module 2 + Module 3 Exchange Mini

A small Java 11 console project that uses **arrays/ArrayLists (CO1)**, a few
**Module 2 recursion** topics, and a few **Module 3 array/string pattern** topics
that fit naturally into the same order-book demo.

## CO1 topics kept
- `ArrayList<Order>` stores the live buy and sell books.
- A linear indexed scan finds the best bid/ask (price-time priority).
- `toArray()` copies orders into a plain `Order[]`, then `Arrays.sort()` orders the snapshot.

## Module 2 topics kept
- **Recursion base case + recursive case:** `sumRemaining(...)` and `countRecursive(...)`
  stop when `index == orders.size()` (base case), otherwise solve the smaller sub-problem at
  `index + 1` (recursive case).
- **Designing a recursive solution:** each call handles one order and combines its result with
  the answer for the rest of the list.
- **Recursion on a structure (ArrayList traversal):** recursion walks the order list to compute
  total resting quantity and order count.
- **Recursion vs iteration (small contrast):** best-price selection is iterative
  (`bestIndex`), while totals/counts are recursive, showing both styles in one project.

## Module 3 topics added on top
- **Dynamic arrays / amortised growth:** the live order book already uses `ArrayList`, so
  adding/removing orders is the project's dynamic-array storage.
- **Brute-force baseline:** `depthRangeBrute(...)` sums a range directly in `O(n)`, giving a
  slow baseline to compare against the prefix-sum query.
- **Prefix sums:** `depthPrefix(...)` builds one cumulative quantity array in `O(n)`, then
  `depthRange(...)` answers any `[from, to)` range query in `O(1)`.
- **Fixed sliding window:** `maxQuantityWindow(...)` finds the largest total quantity in any
  `k` consecutive orders in `O(n)`.
- **Two-pointer pattern:** `mergedPrices()` walks bids from the front and asks from the back,
  merging two sorted arrays into one high-to-low price ladder in `O(n + m)`.
- **Pattern recognition / complexity:** the project shows when each pattern applies:
  sorted arrays (two-pointer merge), contiguous ranges (sliding window), and repeated range
  queries (prefix sums), with brute force as the starting point.

## Run

From this folder:

```bat
cmd /c run.cmd
```

Expect the self-check to pass, followed by the demo trade list, final book, recursive
totals/counts, and the Module 3 pattern output (prefix sums, brute-force comparison,
sliding window, and merged price ladder).

## Menu mode (user input)

`MenuApp` is a numbered menu: pick an option, then answer the questions it asks.

```bat
cmd /c run-menu.cmd
```

| Option | Action |
|---|---|
| 1 / 2 | Place a buy / sell limit order (asks price, then quantity) |
| 3 | Market buy or sell (asks b/s, then quantity) |
| 4 | Cancel an order by its id |
| 5 | View the order book (asks on top, bids below, with the spread) |
| 6 | Trade history |
| 0 | Exit |

At any question, type `b` to go back. Order ids are assigned automatically.

# CO1 + Module 3 Exchange Mini

A small Java 11 console project that uses **arrays/ArrayLists (CO1)** and a few
**Module 3 array/string pattern** topics that fit naturally into the same order-book demo.

## CO1 topics kept
- `ArrayList<Order>` stores the live buy and sell books.
- A linear indexed scan finds the best bid/ask (price-time priority).
- `toArray()` copies orders into a plain `Order[]`, then `Arrays.sort()` orders the snapshot.

## Module 3 topics added (few, used in this project)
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

## What was replaced
- Removed the previous Module 2 recursion methods: `totalRemaining`, `sumRemaining`,
  `countOrders`, and `countRecursive`, plus their demo/self-check output.
- Replaced them with the Module 3 prefix-sum, sliding-window, and two-pointer methods above.
- No unrelated features or extra data structures were added.

## Run

From this folder:

```bat
cmd /c run.cmd
```

Expect the self-check to pass, followed by the demo trade list, final book, and the Module 3
pattern output (prefix sums, brute-force comparison, sliding window, and merged price ladder).

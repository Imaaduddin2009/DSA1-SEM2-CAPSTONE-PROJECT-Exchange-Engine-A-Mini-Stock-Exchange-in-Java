# CO1 + Module 2 Exchange Mini

A small Java 11 console project that uses **arrays/ArrayLists (CO1)** and a few
**Module 2 recursion** topics that fit naturally into the same order-book demo.

## CO1 topics kept
- `ArrayList<Order>` stores the live buy and sell books.
- A linear indexed scan finds the best bid/ask (price-time priority).
- `toArray()` copies orders into a plain `Order[]`, then `Arrays.sort()` orders the snapshot.

## Module 2 topics added (few, used in this project)
- **Recursion base case + recursive case:** `sumRemaining(...)` and `countRecursive(...)`
  stop when `index == orders.size()` (base case), otherwise solve the smaller sub-problem at
  `index + 1` (recursive case).
- **Designing a recursive solution:** each call handles one order and combines its result with
  the answer for the rest of the list.
- **Recursion on a structure (ArrayList traversal):** recursion walks the order list to compute
  total resting quantity and order count.
- **Recursion vs iteration (small contrast):** best-price selection is still iterative
  (`bestIndex`), while totals/counts are recursive, showing both styles in one project.

## What was replaced
- Removed the previous CO2 add-ons: `TradeNode`, `TradeQueue`, `ActionStack`, the stack-based
  undo demo, and the linked-list trade log.
- Replaced them with the Module 2 recursive totals/counts shown in the demo and self-check.

## Run

From this folder:

```bat
cmd /c run.cmd
```

Expect a short self-check followed by the demo trade list, final book, and recursive totals.

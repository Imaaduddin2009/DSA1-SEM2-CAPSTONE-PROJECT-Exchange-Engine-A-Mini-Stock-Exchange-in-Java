# CO1 Exchange Mini

A small Java 11 console project that uses only **arrays** and **ArrayLists**.

Each side of the book is stored in an `ArrayList<Order>`. Best price and time priority are
found by a simple indexed scan. A plain `Order[]` array is made with `toArray()` for the
final book view, then sorted with `Arrays.sort()`. No other collection is used.

## What is included

- `LIMIT` and `MARKET` orders
- price-time priority by arrival order
- best bid, best ask, trades and cancels
- one demo run and one tiny self-check

## What is not included

No heaps, `PriorityQueue`, `HashMap`, milestone algorithms, measurement harness, LCG,
Python or Streamlit.

## Run

From this folder:

```bat
cmd /c run.cmd
```

Expect a short self-check followed by the demo trade list and final book.

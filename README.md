# CO1 + CO2 Exchange Mini

A small Java 11 console project that uses **arrays, ArrayLists, a linked list, a queue,
and a stack**.

## Topics used

### CO1
- `ArrayList<Order>` stores the live buy and sell books.
- A linear indexed scan finds the best bid/ask (price-time priority).
- `toArray()` copies orders into a plain `Order[]`, then `Arrays.sort()` orders the snapshot.

### CO2
- `TradeNode` is a singly linked-list node (`value` + `next`).
- `TradeQueue` is a FIFO queue built on that linked list (`enqueue` at tail, `dequeue` from head).
- `ActionStack` is a LIFO stack backed by an `int[]` with `push`/`pop` and automatic array growth.

## How they work together

- Limit/market commands match against the opposite `ArrayList` book.
- Every executed trade is enqueued into the linked-list `TradeQueue`.
- Every resting limit order id is pushed onto the `ActionStack`.
- `UNDO` pops the latest resting order id and cancels it from the book.
- The final trade log is printed by dequeuing until the queue is empty (FIFO order).

## Run

From this folder:

```bat
cmd /c run.cmd
```

Expect a short self-check followed by the demo trade list, final book, and FIFO trade log.

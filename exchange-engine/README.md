# Exchange Engine (Java 11)

Mini stock exchange: limit and market orders matched by price-time priority.

## Layout

```
core/            engine, milestones, tests
  Side.java      BUY / SELL
  OrderType.java LIMIT / MARKET
  Order.java     one order with mutable remaining quantity
  Trade.java     one completed match
  Book.java      common engine interface: submit, cancel, best prices
  HeapEntry.java immutable (id, price, sequence) stored in a heap
  ArrayOrderHeap.java  hand-written binary heap with comparison/swap counters
  OrderQueue.java      add/peek/poll contract shared by both queue implementations
  JavaOrderQueue.java  java.util.PriorityQueue behind the same queue interface
  HeapBook.java  fast engine: two heaps + id-indexed lazy cancellation
  Command.java   scripted engine instruction (used by the generator and replay)
  Lcg.java       deterministic random numbers + command generator
  Check.java     tiny PASS/FAIL test helper
  Main.java      runs every milestone suite
  MeasurementHarness.java  one growth table each for M1, M3, M4 and M6
  tests/         one test class per milestone
extensions/      placeholder for work beyond the core
report/          written report and demo notes
```

## Build and run (Windows PowerShell)

```powershell
.\run.ps1
```

or manually:

```powershell
javac --release 11 -d out (Get-ChildItem -Recurse -Filter *.java core).FullName
java -cp out core.Main
```

`--release 11` is deliberate: it makes the compiler reject anything newer than Java 11.

# dashboard exporter (Stage 1)

`extensions/dashboard/Export.java` is the only Java bridge between the real project and
the future Streamlit app. It prints **pretty-printed JSON** on stdout and never edits
`core/`. Compile with Java 11 only and no external Java libraries.

## Run it from the project root

```bat
extensions\dashboard\export.cmd examples
extensions\dashboard\export.cmd replay --seed 2026 --count 20 --engine baseline
extensions\dashboard\export.cmd run --file my_commands.txt
extensions\dashboard\export.cmd compare --seed 2026 --count 20
extensions\dashboard\export.cmd measure
extensions\dashboard\export.cmd milestones
```

`export.cmd` compiles all `core/**/*.java` plus `extensions/dashboard/*.java` into
`out-export/` and then calls `extensions.dashboard.Export`. The original `run.cmd`
is untouched and still runs the graded suite.

`--engine` accepts:

| Value | Real class used |
|---|---|
| `baseline` | `core.BaselineBook` |
| `array` | `core.HeapBook` (hand-written array heap) |
| `pq` | `core.HeapBook` with `HeapBook.Backend.JAVA_PRIORITY_QUEUE` |

Default engine is `baseline`.

## Command-file notation for `run --file`

One instruction per line. Blank lines and text after `#` are ignored.

```text
LIMIT 4 BUY 100 x8
MARKET 5 SELL x15
CANCEL 1
```

The leading `x` on quantity is optional. Prices and quantities are whole `long` values.

## JSON schema

Every top-level object has a `command` string.

### `examples`

```json
{
  "command": "examples",
  "selfCheck": {
    "allPassed": true,
    "cases": [
      {
        "name": "A",
        "focusStep": 4,
        "expected": "[(4,2,100,5), (4,3,100,3)]",
        "actual": "[(4,2,100,5), (4,3,100,3)]",
        "passed": true,
        "enginesAgree": true,
        "commands": [],
        "steps": []
      }
    ]
  }
}
```

The expected strings use the project notation `[(buyId,sellId,price,qty), ...]`.
`focusStep` is the command whose trades the example is testing. All three engines
are also checked against each other.

### `replay` and `run`

```json
{
  "command": "replay",
  "seed": 2026,
  "count": 20,
  "engine": "baseline",
  "steps": [],
  "summary": {
    "trades": 8,
    "work": {}
  }
}
```

`run` replaces `seed` with a `file` string. Each step is flat:

```json
{
  "step": 12,
  "command": {
    "type": "LIMIT",
    "id": 12,
    "side": "BUY",
    "price": 100,
    "qty": 8,
    "text": "LIMIT 12 BUY 100 x8"
  },
  "trades": [
    { "buyId": 12, "sellId": 2, "price": 100, "qty": 5 }
  ],
  "bestBid": 99,
  "bestAsk": 101,
  "bids": [[99, 10], [98, 20]],
  "asks": [[101, 10]]
}
```

`CANCEL` commands use `"type":"CANCEL"`, `"id":0`, empty `side`, zero `price`/`qty`,
and an extra `"targetId"` field. `MARKET` commands carry `"price":0`.

`bids` are highest price first; `asks` are lowest price first. Both are `[price, quantity]`
pairs. `bestBid`/`bestAsk` are `-1` for an empty side.

**How the book snapshot is built:** the exporter remembers every LIMIT id it submits
and calls `engine.remainingOf(id)` after each command. Positive remainders are grouped
by price and side. It deliberately does **not** call `bestBid()` or `bestAsk()`, so the
operation counters are not disturbed by inspection.

### `compare`

```json
{
  "command": "compare",
  "seed": 2026,
  "count": 20,
  "identical": true,
  "firstDifference": null,
  "baseline": {},
  "array": {},
  "pq": {}
}
```

`identical` is true only when all three engines produced the same trade list after
every command. `firstDifference` is `null` or an object with `step`, `baseline`,
`array` and `pq`.

Counter objects:

- baseline: `engine`, `examined`, `rejectedOrders`, `discardedMarketUnits`
- heap: `engine`, `comparisons`, `swaps`, `operations`, `rejectedOrders`, `discardedMarketUnits`

### `measure`

```json
{
  "command": "measure",
  "sizes": [1000, 2000, 4000, 8000, 16000],
  "tables": [
    {
      "id": "M1",
      "title": "Duplicate ids: brute pair scan vs count array",
      "bruteLabel": "bruteForce",
      "fastLabel": "countArray",
      "bruteReading": "quadrupled when n doubled, so this is O(n^2)",
      "fastReading": "doubled when n doubled, so this is O(n)",
      "rows": [
        {
          "n": 1000,
          "bruteOps": 499500,
          "fastOps": 3001,
          "bruteRatio": null,
          "fastRatio": null,
          "bruteMs": 0.3,
          "fastMs": 0.0
        }
      ]
    }
  ]
}
```

The first row's ratios are JSON `null` because there is no previous row. The workloads
mirror `core.MeasurementHarness`; operation counts are the evidence, milliseconds are
machine-dependent.

### `milestones`

```json
{
  "command": "milestones",
  "items": []
}
```

Each item has `id`, `title`, `explanation` and `data`. The `data` object is tailored to
its chart:

| Milestone | Chart data in `data` |
|---|---|
| M1 | `ids`, `counts[{id,count}]`, `repeats`, `distinct`, `firstRepeat`, `bruteOps`, `fastOps` |
| M2 | `quantities`, `target`, `subsets`, brute/memo counts and work |
| M3 | `levels[{price,quantity,cumulative}]`, `queries[{price,brute,prefix}]` |
| M4 | `prices`, `k`, `windows[{start,end,mean,volatility,lower,upper}]` |
| M5 | `levels`, `lowerSteps[{low,high,mid,value,decision}]`, `upperSteps`, fill results |
| M6 | Example A `trades`, `baselineExamined`, `heapOperations`, `agreed` |
| M7 | `prices`, `k`, `maxima`, `minima`, brute/deque operation counts |

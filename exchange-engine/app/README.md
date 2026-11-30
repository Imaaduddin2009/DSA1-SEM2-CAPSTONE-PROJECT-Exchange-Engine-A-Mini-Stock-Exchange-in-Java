# Streamlit dashboard

This app draws the real Java exchange engine. It does not reimplement the engine in Python.

## Windows setup (once)

From the `exchange-engine` folder:

```bat
python -m pip install -r requirements.txt
```

Java 11 or newer must be available. The default `java` and `javac` commands are read from
the sidebar. If they are not on your PATH, type the full quoted path there.

## Run

```bat
cd exchange-engine
streamlit run app\app.py
```

Streamlit prints a local web address (usually `http://localhost:8501`). Open it in a browser.

## What the app shows so far

- Sidebar: Java command, Java compiler, seed, command count, and engine choice.
- Page 1 **Order book**: the book after the last replay command, with:
  - best bid, best ask and spread;
  - a cumulative depth chart (green bids, red asks);
  - the top five price levels on each side;
  - a short plain-words explanation.
- Page 2 **Replay**: a slider plus Play/Pause that steps through commands, showing:
  - the current command in plain words;
  - the trades it produced, highlighted green/red;
  - the book after that command (same depth chart);
  - a trade-price chart with the current trades starred;
  - a running trade tape.
- Page 3 **Try it yourself**: type your own `LIMIT`, `MARKET` and `CANCEL` commands, or build
  one order with widgets, then run them through the selected real Java engine. It shows a
  command-by-command log, the trades, and the final green/red book.

The app compiles `core/**/*.java` and `extensions/dashboard/*.java` into `out-export/`
when needed, then calls `extensions.dashboard.Export replay ...` or `Export run ...`
with `subprocess`.
Results are cached with `st.cache_data`; the **Rebuild Java classes** button forces a
fresh compile and clears the cache.

Later stages will add Slow vs fast, Measurements, Milestones, and offline replay data.

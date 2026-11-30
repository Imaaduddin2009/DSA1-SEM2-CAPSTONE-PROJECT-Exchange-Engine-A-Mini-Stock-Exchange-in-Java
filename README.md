# Exchange Engine

A Java 11 mini stock exchange engine with a test harness and a Streamlit dashboard.
All source code lives under `exchange-engine/`.

## Run the Java checks

From this repository root:

```bat
cmd /c "exchange-engine\run.cmd"
```

Expect 575 passing checks and `ALL CHECKS PASSED`.

## Run the dashboard

```bat
cd exchange-engine
python -m pip install -r requirements.txt
streamlit run app\app.py
```

Open the local address Streamlit prints, then choose a page in the sidebar:

1. Order book
2. Replay
3. Try it yourself

The dashboard calls the real Java engine through `extensions.dashboard.Export`; it does not
reimplement matching in Python.

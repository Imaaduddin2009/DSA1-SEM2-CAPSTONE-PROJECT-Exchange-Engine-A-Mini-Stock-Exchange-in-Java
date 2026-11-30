"""Streamlit dashboard for the Java exchange engine.

Stage 4 adds Page 3: Try it yourself.
Python only runs the Java exporter, reads its JSON, and draws charts.
"""

from __future__ import annotations

import json
import os
import shlex
import subprocess
import tempfile
import time
from pathlib import Path
from typing import Any, Dict, List, Sequence, Tuple

import pandas as pd
import plotly.graph_objects as go
import streamlit as st

# Project root is the parent of the app/ folder.
ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "out-export"
EXPORT_CLASS = OUT_DIR / "extensions" / "dashboard" / "Export.class"

BID_COLOR = "#2ca02c"  # green = buy orders
ASK_COLOR = "#d62728"  # red = sell orders


def split_command(text: str) -> List[str]:
    """Split a sidebar command string, keeping quoted paths with spaces together."""
    posix = os.name != "nt"
    parts = shlex.split(text, posix=posix)
    cleaned = []
    for part in parts:
        if len(part) >= 2 and part[0] == part[-1] and part[0] in ("'", '"'):
            cleaned.append(part[1:-1])
        else:
            cleaned.append(part)
    return cleaned


def source_files() -> List[Path]:
    """Every Java file the exporter needs: the real core plus the exporter itself."""
    core_files = sorted((ROOT / "core").rglob("*.java"))
    extension_files = sorted((ROOT / "extensions" / "dashboard").glob("*.java"))
    return core_files + extension_files


def ensure_compiled(compiler_command: str, force: bool = False) -> None:
    """Compile the Java classes once, or again when a source file is newer."""
    sources = source_files()
    if not force and EXPORT_CLASS.exists():
        class_time = EXPORT_CLASS.stat().st_mtime
        if all(class_time >= source.stat().st_mtime for source in sources):
            return

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    command = split_command(compiler_command)
    if not command:
        raise RuntimeError("The Java compiler command is empty.")

    command += ["--release", "11", "-d", str(OUT_DIR)]
    command += [str(source) for source in sources]
    completed = subprocess.run(
        command,
        cwd=str(ROOT),
        capture_output=True,
        text=True,
        encoding="utf-8",
    )
    if completed.returncode != 0:
        details = (completed.stderr or completed.stdout or "").strip()
        raise RuntimeError("Java compilation failed.\n" + details)


def run_export(arguments: Sequence[str], java_command: str, compiler_command: str) -> Dict[str, Any]:
    """Call extensions.dashboard.Export and return its parsed JSON."""
    ensure_compiled(compiler_command)

    command = split_command(java_command)
    if not command:
        raise RuntimeError("The Java command is empty.")

    command += ["-cp", str(OUT_DIR), "extensions.dashboard.Export"]
    command += list(arguments)

    completed = subprocess.run(
        command,
        cwd=str(ROOT),
        capture_output=True,
        text=True,
        encoding="utf-8",
    )
    if completed.returncode != 0:
        details = (completed.stderr or completed.stdout or "").strip()
        raise RuntimeError("The Java exporter failed.\n" + details)

    try:
        return json.loads(completed.stdout)
    except json.JSONDecodeError as error:
        raise RuntimeError("The Java exporter did not return valid JSON.\n" + str(error))


@st.cache_data(show_spinner="Replaying the real Java engine…")
def load_replay(
    seed: int,
    count: int,
    engine: str,
    java_command: str,
    compiler_command: str,
) -> Dict[str, Any]:
    """Cached replay call. Changing any sidebar value creates a new cache entry."""
    return run_export(
        ["replay", "--seed", str(seed), "--count", str(count), "--engine", engine],
        java_command,
        compiler_command,
    )


@st.cache_data(show_spinner="Running your commands in the Java engine…")
def run_custom_script(
    script: str,
    engine: str,
    java_command: str,
    compiler_command: str,
) -> Dict[str, Any]:
    """Run a user-written command file through the real Java exporter."""
    with tempfile.NamedTemporaryFile(
        mode="w", encoding="utf-8", suffix=".txt", delete=False
    ) as handle:
        handle.write(script)
        script_path = Path(handle.name)
    try:
        result = run_export(
            ["run", "--file", str(script_path), "--engine", engine],
            java_command,
            compiler_command,
        )
    finally:
        try:
            script_path.unlink()
        except OSError:
            pass

    if "error" in result:
        raise RuntimeError(result["error"])
    return result


def depth_frame(levels: Sequence[Sequence[int]], side_name: str) -> pd.DataFrame:
    """Turn [[price, quantity], ...] into a small table with a running total."""
    rows = []
    cumulative = 0
    for price, quantity in levels:
        cumulative += int(quantity)
        rows.append(
            {
                "Price": int(price),
                "Quantity": int(quantity),
                "Cumulative": cumulative,
                "Side": side_name,
            }
        )
    return pd.DataFrame(rows, columns=["Price", "Quantity", "Cumulative", "Side"])


def plotly_template() -> str:
    """Follow the Streamlit light/dark theme so the chart stays readable."""
    try:
        base = st.get_option("theme.base") or "light"
    except Exception:
        base = "light"
    return "plotly_dark" if str(base).lower() == "dark" else "plotly_white"


def depth_chart(bids: pd.DataFrame, asks: pd.DataFrame) -> go.Figure:
    """Draw cumulative quantity: green bids on the left, red asks on the right."""
    figure = go.Figure()

    if not bids.empty:
        figure.add_trace(
            go.Scatter(
                x=bids["Price"],
                y=bids["Cumulative"],
                name="Bids (buy orders)",
                mode="lines+markers",
                line={"color": BID_COLOR, "shape": "hv", "width": 2},
                marker={"color": BID_COLOR, "size": 5},
                fill="tozeroy",
                fillcolor="rgba(44,160,44,0.12)",
                hovertemplate="Bid price %{x}<br>Cumulative %{y}<extra></extra>",
            )
        )
    else:
        figure.add_annotation(text="No bids waiting", x=0.5, y=0.5, showarrow=False)

    if not asks.empty:
        figure.add_trace(
            go.Scatter(
                x=asks["Price"],
                y=asks["Cumulative"],
                name="Asks (sell orders)",
                mode="lines+markers",
                line={"color": ASK_COLOR, "shape": "hv", "width": 2},
                marker={"color": ASK_COLOR, "size": 5},
                fill="tozeroy",
                fillcolor="rgba(214,39,40,0.12)",
                hovertemplate="Ask price %{x}<br>Cumulative %{y}<extra></extra>",
            )
        )
    else:
        figure.add_annotation(text="No asks waiting", x=0.5, y=0.9, showarrow=False)

    figure.update_layout(
        title="Order-book depth",
        xaxis_title="Price",
        yaxis_title="Cumulative quantity waiting",
        template=plotly_template(),
        hovermode="x unified",
        legend={"orientation": "h", "y": 1.02, "x": 0},
        margin={"l": 60, "r": 20, "t": 70, "b": 60},
    )
    return figure


def show_level_table(title: str, frame: pd.DataFrame, color: str) -> None:
    """Show the first five price levels of one side."""
    st.markdown(
        f"<h4 style='color:{color};'>{title}</h4>",
        unsafe_allow_html=True,
    )
    visible = frame[["Price", "Quantity", "Cumulative"]].head(5)
    if visible.empty:
        st.caption("Nothing waiting on this side.")
        return
    st.dataframe(visible, width="stretch", hide_index=True)


def get_replay() -> Dict[str, Any]:
    """Load the cached replay from the sidebar settings, with a friendly failure path."""
    seed = int(st.session_state["seed"])
    count = int(st.session_state["count"])
    engine = str(st.session_state["engine"])
    java_command = str(st.session_state["java_command"])
    compiler_command = str(st.session_state["compiler_command"])

    try:
        replay = load_replay(seed, count, engine, java_command, compiler_command)
    except FileNotFoundError as error:
        st.error(
            "I could not find the Java program. Check the Java command and Java compiler "
            "in the sidebar, then try again.\n\n" + str(error)
        )
        st.stop()
    except RuntimeError as error:
        st.error(str(error))
        st.stop()

    if not replay.get("steps"):
        st.warning("This replay produced no commands. Increase the number of commands.")
        st.stop()
    return replay


def render_book_snapshot(
    snapshot: Dict[str, Any],
    caption_text: str,
    show_explainer: bool = True,
) -> None:
    """Shared book view: metrics, depth chart and top-five tables."""
    bids = depth_frame(snapshot.get("bids", []), "bid")
    asks = depth_frame(snapshot.get("asks", []), "ask")

    best_bid = int(snapshot.get("bestBid", -1))
    best_ask = int(snapshot.get("bestAsk", -1))
    spread = best_ask - best_bid if best_bid > 0 and best_ask > 0 else None

    st.caption(caption_text)
    left, middle, right = st.columns(3)
    left.metric("Best bid — highest buy", best_bid if best_bid > 0 else "none")
    middle.metric("Best ask — lowest sell", best_ask if best_ask > 0 else "none")
    right.metric("Spread", spread if spread is not None else "n/a")

    st.plotly_chart(depth_chart(bids, asks), width="stretch")
    st.caption(
        "Green is buy orders and red is sell orders; the height shows how much is waiting "
        "at that price or better."
    )

    if show_explainer:
        st.markdown(
            "**Plain words:** A *bid* is someone promising to buy, and an *ask* is someone "
            "promising to sell. The best bid is the highest price a buyer will pay, the best "
            "ask is the lowest price a seller will accept, and the spread is the gap between "
            "them. The chart adds up quantity as prices move away from the best price, so you "
            "can see how much could trade before the price gets worse."
        )

    bid_column, ask_column = st.columns(2)
    with bid_column:
        show_level_table("Top 5 bids (green — buyers)", bids, BID_COLOR)
    with ask_column:
        show_level_table("Top 5 asks (red — sellers)", asks, ASK_COLOR)


def page_order_book() -> None:
    """Page 1: the book after the last generated command."""
    st.title("Page 1 — Order book")
    st.write(
        "This page shows the exchange after the last command in the replay. "
        "The numbers come from the real Java engine, not from a Python copy."
    )
    replay = get_replay()
    snapshot = replay["steps"][-1]
    render_book_snapshot(
        snapshot,
        f"Book after command {snapshot['step']} of {replay['count']} "
        f"(seed {replay['seed']}, engine {replay['engine']}).",
    )


def describe_command(command: Dict[str, Any]) -> str:
    """Turn one flat command object into a plain sentence."""
    kind = command.get("type")
    if kind == "LIMIT":
        return (
            f"Order {command['id']}: {command['side']} LIMIT "
            f"{command['qty']} @ {command['price']}"
        )
    if kind == "MARKET":
        return (
            f"Order {command['id']}: {command['side']} MARKET "
            f"{command['qty']} at the best price available"
        )
    return f"Cancel order {command['targetId']}: remove any leftover quantity from the book."


def command_log_frame(steps: Sequence[Dict[str, Any]]) -> pd.DataFrame:
    """A readable log of each user command and the trades it caused."""
    rows = []
    for step in steps:
        words = []
        for trade in step.get("trades", []):
            words.append(
                f"order {trade['buyId']} bought {trade['qty']} @ {trade['price']} "
                f"from order {trade['sellId']}"
            )
        rows.append(
            {
                "Step": step["step"],
                "Command": step["command"].get("text") or describe_command(step["command"]),
                "Trades": "; ".join(words) if words else "none",
            }
        )
    return pd.DataFrame(rows, columns=["Step", "Command", "Trades"])


def render_trade_highlight(trades: Sequence[Dict[str, Any]]) -> None:
    """Make the trades from the current command impossible to miss."""
    if not trades:
        st.info(
            "No trades in this command. The order either rested quietly in the book, "
            "was cancelled, or found nothing it could match."
        )
        return

    st.markdown("**Trades produced right now**")
    for trade in trades:
        buy = trade["buyId"]
        sell = trade["sellId"]
        price = int(trade["price"])
        quantity = int(trade["qty"])
        value = price * quantity
        st.markdown(
            f"""
            <div style="border-left:6px solid {BID_COLOR}; background:rgba(44,160,44,0.08);
                        padding:10px; border-radius:6px; margin-bottom:8px;">
              <span style="color:{BID_COLOR}; font-weight:bold;">BUY order {buy}</span>
              matched
              <span style="color:{ASK_COLOR}; font-weight:bold;">SELL order {sell}</span>
              — <b>{quantity}</b> units at <b>{price}</b> (value {value:,}).
            </div>
            """,
            unsafe_allow_html=True,
        )


def trade_tape_frame(steps: Sequence[Dict[str, Any]], upto: int) -> pd.DataFrame:
    """Every trade from step 1 up to and including the current step."""
    rows = []
    for step in steps[:upto]:
        for trade in step.get("trades", []):
            price = int(trade["price"])
            quantity = int(trade["qty"])
            rows.append(
                {
                    "Step": step["step"],
                    "Buy": trade["buyId"],
                    "Sell": trade["sellId"],
                    "Price": price,
                    "Qty": quantity,
                    "Value": price * quantity,
                }
            )
    return pd.DataFrame(
        rows,
        columns=["Step", "Buy", "Sell", "Price", "Qty", "Value"],
    )


def price_chart(
    steps: Sequence[Dict[str, Any]],
    upto: int,
    current_step: int,
) -> go.Figure:
    """Trade prices over time, with the current command's trades starred."""
    trades: List[Tuple[int, int]] = []
    for step in steps[:upto]:
        for trade in step.get("trades", []):
            trades.append((step["step"], int(trade["price"])))

    figure = go.Figure()
    if trades:
        figure.add_trace(
            go.Scatter(
                x=[item[0] for item in trades],
                y=[item[1] for item in trades],
                name="Trade price",
                mode="lines+markers",
                line={"color": "#9467bd", "width": 2},
                marker={"color": "#9467bd", "size": 6},
                hovertemplate="Command %{x}<br>Trade price %{y}<extra></extra>",
            )
        )
    else:
        figure.add_annotation(text="No trades yet — keep stepping", x=0.5, y=0.5, showarrow=False)

    shown_steps = list(range(1, upto + 1))
    best_bids = [
        None if step["bestBid"] < 0 else step["bestBid"]
        for step in steps[:upto]
    ]
    best_asks = [
        None if step["bestAsk"] < 0 else step["bestAsk"]
        for step in steps[:upto]
    ]
    figure.add_trace(
        go.Scatter(
            x=shown_steps, y=best_bids, name="Best bid",
            mode="lines", line={"color": BID_COLOR, "dash": "dot", "width": 2},
        )
    )
    figure.add_trace(
        go.Scatter(
            x=shown_steps, y=best_asks, name="Best ask",
            mode="lines", line={"color": ASK_COLOR, "dash": "dot", "width": 2},
        )
    )

    current_prices = [price for step, price in trades if step == current_step]
    if current_prices:
        figure.add_trace(
            go.Scatter(
                x=[current_step] * len(current_prices),
                y=current_prices,
                name="Trades now",
                mode="markers",
                marker={
                    "size": 17,
                    "symbol": "star",
                    "color": "#ff7f0e",
                    "line": {"color": "#7f3f00", "width": 1},
                },
                hovertemplate="This command<br>Price %{y}<extra></extra>",
            )
        )

    figure.update_layout(
        title="Trade prices over time",
        xaxis_title="Command number",
        yaxis_title="Price",
        template=plotly_template(),
        hovermode="x unified",
        legend={"orientation": "h", "y": 1.02, "x": 0},
        margin={"l": 60, "r": 20, "t": 70, "b": 60},
    )
    return figure


def page_replay() -> None:
    """Page 2: step through the commands with Play/Pause."""
    st.title("Page 2 — Replay")
    st.write(
        "Move the slider, or press Play, to watch the exchange one command at a time. "
        "Each step shows what the command asked for, what trades it caused, and the book "
        "left behind."
    )
    replay = get_replay()
    steps = replay["steps"]
    max_step = len(steps)

    if "replay_step" not in st.session_state:
        st.session_state.replay_step = 1
    if "playing" not in st.session_state:
        st.session_state.playing = False
    if "advance_requested" not in st.session_state:
        st.session_state.advance_requested = False

    st.session_state.replay_step = min(max(1, int(st.session_state.replay_step)), max_step)
    if st.session_state.advance_requested:
        st.session_state.advance_requested = False
        if st.session_state.replay_step < max_step:
            st.session_state.replay_step += 1

    play_column, pause_column, slider_column = st.columns([1, 1, 4])
    with play_column:
        if st.button("▶ Play", key="play_replay"):
            if st.session_state.replay_step >= max_step:
                st.session_state.replay_step = 1
            st.session_state.playing = True
    with pause_column:
        if st.button("⏸ Pause", key="pause_replay"):
            st.session_state.playing = False
            st.session_state.advance_requested = False
    with slider_column:
        current_step = int(
            st.slider(
                "Command",
                min_value=1,
                max_value=max_step,
                key="replay_step",
            )
        )

    snapshot = steps[current_step - 1]

    st.caption(
        f"Command {current_step} of {max_step} — seed {replay['seed']}, "
        f"engine {replay['engine']}."
    )
    st.markdown(f"### {describe_command(snapshot['command'])}")
    render_trade_highlight(snapshot.get("trades", []))

    render_book_snapshot(
        snapshot,
        f"Book after command {current_step}.",
        show_explainer=False,
    )

    st.plotly_chart(
        price_chart(steps, current_step, current_step),
        width="stretch",
    )
    st.caption(
        "Each dot is a trade price. The orange star marks trades from this command; "
        "the dotted green and red lines show the best bid and best ask after each command."
    )

    st.markdown("**Running trade tape**")
    tape = trade_tape_frame(steps, current_step)
    if tape.empty:
        st.caption("No trades yet. Step forward until an order crosses the book.")
    else:
        st.dataframe(tape, width="stretch", hide_index=True, height=260)
    st.caption("The tape lists every trade up to the current command, oldest first.")

    if st.session_state.playing:
        if current_step >= max_step:
            st.session_state.playing = False
            st.caption("Replay reached the end. Press Play to start again.")
        else:
            time.sleep(0.35)
            st.session_state.advance_requested = True
            st.rerun()


def page_custom() -> None:
    """Page 3: run a hand-written command script through the real Java engine."""
    st.title("Page 3 — Try it yourself")
    st.write(
        "Write your own orders and press Run. The Java engine decides what matches; "
        "Python only shows the result."
    )

    example = (
        "# LIMIT <id> <BUY|SELL> <price> x<qty>\n"
        "# MARKET <id> <BUY|SELL> x<qty>\n"
        "# CANCEL <id>\n"
        "LIMIT 1 BUY 100 x10\n"
        "LIMIT 2 SELL 101 x6\n"
        "LIMIT 3 SELL 100 x4\n"
        "MARKET 4 BUY x5\n"
        "CANCEL 2\n"
    )
    if "script_text" not in st.session_state:
        st.session_state.script_text = example
    if "custom_result" not in st.session_state:
        st.session_state.custom_result = None
    if "custom_result_script" not in st.session_state:
        st.session_state.custom_result_script = None

    st.markdown(
        "**Notation:** `LIMIT 1 BUY 100 x5` means order 1 promises to buy 5 units at 100. "
        "`MARKET 2 SELL x3` sells 3 units at the best price available. `CANCEL 1` removes "
        "whatever is left of order 1. Lines starting with `#` are comments. The `x` before "
        "a quantity is optional."
    )

    with st.expander("Build one order", expanded=False):
        kind_column, side_column, id_column, price_column, qty_column = st.columns(5)
        with kind_column:
            kind = st.selectbox("Type", ["LIMIT", "MARKET", "CANCEL"], key="custom_kind")
        with side_column:
            side = st.selectbox("Side", ["BUY", "SELL"], key="custom_side")
        with id_column:
            order_id = st.number_input(
                "Order / target id", min_value=1, max_value=999999,
                value=1, step=1, key="custom_id",
            )
        with price_column:
            price = st.number_input(
                "Limit price", min_value=1, max_value=10_000_000,
                value=100, step=1, key="custom_price", disabled=(kind != "LIMIT"),
            )
        with qty_column:
            quantity = st.number_input(
                "Quantity", min_value=1, max_value=1_000_000,
                value=5, step=1, key="custom_qty", disabled=(kind == "CANCEL"),
            )
        if st.button("Add to script", key="add_custom_order"):
            if kind == "LIMIT":
                line = f"LIMIT {int(order_id)} {side} {int(price)} x{int(quantity)}"
            elif kind == "MARKET":
                line = f"MARKET {int(order_id)} {side} x{int(quantity)}"
            else:
                line = f"CANCEL {int(order_id)}"
            existing = str(st.session_state.script_text).rstrip()
            st.session_state.script_text = (
                (existing + "\n" + line + "\n") if existing else (line + "\n")
            )

    example_column, clear_column, _ = st.columns([1, 1, 3])
    if example_column.button("Load example", key="load_custom_example"):
        st.session_state.script_text = example
    if clear_column.button("Clear script", key="clear_custom_script"):
        st.session_state.script_text = ""

    script = st.text_area(
        "Command script",
        key="script_text",
        height=190,
        help="One command per line. Comments start with #.",
    )

    engine = str(st.session_state["engine"])
    java_command = str(st.session_state["java_command"])
    compiler_command = str(st.session_state["compiler_command"])

    if st.button("Run my script", key="run_custom_script", type="primary"):
        if not script.strip():
            st.warning("Type at least one command, or press Load example.")
        else:
            try:
                result = run_custom_script(script, engine, java_command, compiler_command)
            except (FileNotFoundError, RuntimeError, ValueError) as error:
                st.error(
                    "Java could not run that script. Check the notation above and the Java "
                    "settings in the sidebar.\n\n" + str(error)
                )
            else:
                st.session_state.custom_result = result
                st.session_state.custom_result_script = script

    result = st.session_state.custom_result
    if result is None:
        st.info(
            "Nothing has run yet. Press **Run my script** to see the trades and the book "
            "produced by your orders."
        )
        return

    if st.session_state.custom_result_script != script:
        st.info("You changed the script since the last run. Press Run my script to refresh.")

    steps = result.get("steps", [])
    if not steps:
        st.warning("The Java engine read no commands. Add a line such as `LIMIT 1 BUY 100 x5`.")
        return

    last = steps[-1]
    summary = result.get("summary", {})
    work = summary.get("work", {})
    work_label = "Orders examined (slow scan)" if "examined" in work else "Heap operations"
    work_value = work.get("examined", work.get("operations", 0))
    best_bid = int(last.get("bestBid", -1))
    best_ask = int(last.get("bestAsk", -1))

    st.markdown("### Results from the real Java engine")
    first, second, third, fourth, fifth = st.columns(5)
    first.metric("Commands", result.get("count", len(steps)))
    second.metric("Trades", summary.get("trades", 0))
    third.metric(work_label, work_value)
    fourth.metric("Best bid", best_bid if best_bid > 0 else "none")
    fifth.metric("Best ask", best_ask if best_ask > 0 else "none")
    st.caption(
        f"Engine: {result.get('engine', engine)}. Rejected orders: "
        f"{work.get('rejectedOrders', 0)}. Market units discarded: "
        f"{work.get('discardedMarketUnits', 0)}."
    )
    st.markdown(
        "**Plain words:** Orders wait in the book until a buyer and seller agree on a price. "
        "The log below says what each command asked for and whether Java found a match. "
        "A *limit* order names its price; a *market* order accepts whatever is best."
    )

    st.markdown("### What happened, command by command")
    st.dataframe(command_log_frame(steps), width="stretch", hide_index=True)

    st.markdown("### Trades your script caused")
    tape = trade_tape_frame(steps, len(steps))
    if tape.empty:
        st.caption("No trades yet. A buyer and seller must agree on a price before a trade happens.")
    else:
        st.dataframe(tape, width="stretch", hide_index=True, height=260)

    render_book_snapshot(
        last,
        f"Book after your last command ({len(steps)} commands, "
        f"engine {result.get('engine', engine)}).",
    )


def main() -> None:
    """Set up the page shell and sidebar."""
    st.set_page_config(page_title="Exchange Engine Dashboard", layout="wide")

    st.sidebar.title("Exchange dashboard")
    st.sidebar.markdown("**Pages**")
    page = st.sidebar.radio(
        "Choose a page",
        ["1. Order book", "2. Replay", "3. Try it yourself"],
        label_visibility="collapsed",
    )

    st.sidebar.markdown("---")
    st.sidebar.markdown("**Engine settings**")
    st.sidebar.text_input("Java command", value="java", key="java_command")
    st.sidebar.text_input("Java compiler", value="javac", key="compiler_command")
    st.sidebar.caption("Change these if java/javac are not on your PATH.")

    st.sidebar.number_input("Random seed", min_value=0, max_value=2**31 - 1,
                            value=5150, step=1, key="seed")
    st.sidebar.number_input("Number of commands", min_value=1, max_value=5000,
                            value=200, step=50, key="count")
    st.sidebar.selectbox("Engine", ["baseline", "array", "pq"], key="engine")

    if st.sidebar.button("Rebuild Java classes"):
        st.cache_data.clear()
        try:
            ensure_compiled(str(st.session_state["compiler_command"]), force=True)
            st.sidebar.success("Java exporter rebuilt.")
        except (FileNotFoundError, RuntimeError) as error:
            st.sidebar.error(str(error))

    st.sidebar.markdown("---")
    st.sidebar.caption("Stage 4 adds Page 3. Later stages add comparison, measurements, milestones and offline replay.")

    if page.startswith("1."):
        page_order_book()
    elif page.startswith("2."):
        page_replay()
    elif page.startswith("3."):
        page_custom()


if __name__ == "__main__":
    main()

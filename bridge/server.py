from flask import Flask, request, jsonify
from datetime import datetime, timezone
from signal_engine import generate_signal
from math import isfinite

app = Flask(__name__)

latest = {
    "symbol": "XAUUSD",
    "bid": None,
    "ask": None,
    "updated": None,
    "signal": "WAITING",
    "zones": {"BUY": [], "SELL": []},
    "reason": "Menunggu data MT5"
}

@app.post("/mt5")
def mt5():
    global latest
    data = request.get_json(silent=True)

    try:
        bid = float(data["bid"])
        ask = float(data["ask"])

        if not (isfinite(bid) and isfinite(ask)
                and 0 < bid <= ask):
            raise ValueError()

        m5 = data.get("M5", [])
        m15 = data.get("M15", [])
        h1 = data.get("H1", [])

        result = generate_signal(
            m5, m15, h1, bid, ask
        )

    except (TypeError, ValueError, KeyError, AttributeError):
        return jsonify({"ok": False,
                        "error": "Data tidak sah"}), 400

    latest = {
        "symbol": data.get("symbol", "XAUUSD"),
        "bid": bid,
        "ask": ask,
        "updated": datetime.now(timezone.utc).isoformat(),
        **result
    }

    return jsonify({"ok": True})

@app.get("/snapshot")
def snapshot():
    result = latest.copy()

    if result["updated"]:
        updated = datetime.fromisoformat(result["updated"])
        age = (datetime.now(timezone.utc) - updated).total_seconds()

        if age > 10:
            result["signal"] = "WAITING"
            result["reason"] = "Data harga sudah lapuk"
            for key in ("entry", "sl", "tp", "rr"):
                result.pop(key, None)

    return jsonify(result)

if __name__ == "__main__":
    app.run(host="127.0.0.1", port=5000)

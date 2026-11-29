def find_snr(candles):
    support = []
    resistance = []

    for i in range(2, len(candles)-2):
        window = candles[i-2:i+3]
        low = candles[i]["low"]
        high = candles[i]["high"]

        if low == min(c["low"] for c in window):
            support.append(low)

        if high == max(c["high"] for c in window):
            resistance.append(high)

    return {
        "support": sorted(set(support)),
        "resistance": sorted(set(resistance))
    }

def detect_breakout(candles, level):
    if len(candles) < 2:
        return None

    prev = candles[-2]
    last = candles[-1]

    if prev["close"] <= level < last["close"]:
        return "BUY"

    if prev["close"] >= level > last["close"]:
        return "SELL"

    return None


def detect_inside_bar(candles):
    if len(candles) < 3:
        return None

    mother = candles[-3]
    inside = candles[-2]
    last = candles[-1]

    if inside["high"] < mother["high"] and inside["low"] > mother["low"]:
        if last["close"] > mother["high"]:
            return "BUY"

        if last["close"] < mother["low"]:
            return "SELL"

    return None

def ema(values, period):
    if len(values) < period:
        return None
    result = sum(values[:period]) / period
    k = 2 / (period + 1)
    for value in values[period:]:
        result = value * k + result * (1-k)
    return result


def detect_trend(candles):
    closes = [c["close"] for c in candles]
    fast = ema(closes, 20)
    slow = ema(closes, 50)

    if fast is None or slow is None:
        return "WAITING"

    if closes[-1] > fast > slow:
        return "BULLISH"

    if closes[-1] < fast < slow:
        return "BEARISH"

    return "SIDEWAYS"

def standby_zones(candles, price, width=2.0):
    snr = find_snr(candles)
    buy = []
    sell = []
    half = width / 2

    for level in reversed(snr["support"]):
        if level + half <= price:
            if all(abs(level-z["level"]) >= width for z in buy):
                buy.append({
                    "level": level,
                    "low": round(level-half, 2),
                    "high": round(level+half, 2),
                    "status": "STANDBY"
                })
        if len(buy) == 3:
            break

    for level in snr["resistance"]:
        if level - half >= price:
            if all(abs(level-z["level"]) >= width for z in sell):
                sell.append({
                    "level": level,
                    "low": round(level-half, 2),
                    "high": round(level+half, 2),
                    "status": "STANDBY"
                })
        if len(sell) == 3:
            break

    return {"BUY": buy, "SELL": sell}

def confirm_entry(candles, zone, side):
    if len(candles) < 3:
        return False

    last = candles[-1]

    touched = (
        last["low"] <= zone["high"]
        and last["high"] >= zone["low"]
    )

    if not touched:
        return False

    if side == "BUY":
        return (
            last["close"] > last["open"]
            and last["close"] > zone["high"]
        )

    if side == "SELL":
        return (
            last["close"] < last["open"]
            and last["close"] < zone["low"]
        )

    return False

def calculate_sl_tp(entry, zone, side, candle):
    buffer = 0.30

    if side == "BUY":
        sl = min(zone["low"], candle["low"]) - buffer
        risk = entry - sl
        if risk <= 0 or risk > 5.0:
            return None
        tp = entry + max(10.0, risk * 2)

    elif side == "SELL":
        sl = max(zone["high"], candle["high"]) + buffer
        risk = sl - entry
        if risk <= 0 or risk > 5.0:
            return None
        tp = entry - max(10.0, risk * 2)

    else:
        return None

    return {
        "entry": round(entry, 2),
        "sl": round(sl, 2),
        "tp": round(tp, 2),
        "rr": round(abs(tp-entry)/risk, 2)
    }

def generate_signal(m5, m15, h1, bid, ask):
    result = {
        "signal": "WAITING",
        "zones": {"BUY": [], "SELL": []}
    }

    if min(len(m5), len(m15), len(h1)) < 50:
        result["reason"] = "Data candle belum cukup"
        return result

    trends = {
        "M5": detect_trend(m5),
        "M15": detect_trend(m15),
        "H1": detect_trend(h1)
    }

    result["trends"] = trends

    zones = standby_zones(m15[:-1], m5[-2]["close"])
    result["zones"] = zones

    for side in ["BUY", "SELL"]:
        direction = "BULLISH" if side == "BUY" else "BEARISH"

        if not all(t == direction for t in trends.values()):
            continue

        for zone in zones[side]:
            if not confirm_entry(m5, zone, side):
                continue

            level = zone["high"] if side == "BUY" else zone["low"]

            breakout = detect_breakout(m5, level)
            inside = detect_inside_bar(m5)

            if breakout != side and inside != side:
                continue

            entry = ask if side == "BUY" else bid

            if abs(entry - m5[-1]["close"]) > 0.5:
                continue

            trade = calculate_sl_tp(entry, zone, side, m5[-1])

            if trade:
                result.update(trade)
                result["signal"] = side
                result["reason"] = "Trend + SNR + Confirmation"
                return result

    result["reason"] = "Menunggu setup yang sesuai"
    return result

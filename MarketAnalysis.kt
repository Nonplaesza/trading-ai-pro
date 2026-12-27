package com.example.btcfuturesai

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Candle(val time: Long, val open: Double, val high: Double, val low: Double, val close: Double, val volume: Double)
data class Analysis(
    val signal: String, val score: Int, val reasons: List<String>, val entry: Double,
    val stop: Double, val tp1: Double, val tp2: Double, val tp3: Double,
    val ema9: Double, val ema21: Double, val ema50: Double, val ema200: Double,
    val rsi: Double, val macd: Double, val macdSignal: Double, val atr: Double,
    val bbUpper: Double, val bbLower: Double, val vwap: Double,
    val trend: String, val pattern: String, val support: Double, val resistance: Double,
    val volumeState: String, val structure: String, val riskReward: String
)
data class ExtraMarketData(val fundingRate: String = "—", val openInterest: String = "—", val longShort: String = "—")
data class BacktestStats(val trades: Int, val wins: Int, val losses: Int, val winRate: Double, val profitFactor: Double, val maxDrawdown: Double)

object TechnicalAnalyzer {
    private fun ema(values: List<Double>, period: Int): Double {
        if (values.isEmpty()) return 0.0
        val k = 2.0 / (period + 1.0)
        return values.drop(1).fold(values.first()) { acc, v -> v * k + acc * (1 - k) }
    }
    private fun emaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = mutableListOf(values.first())
        values.drop(1).forEach { out += it * k + out.last() * (1 - k) }
        return out
    }
    private fun rsi(v: List<Double>, p: Int = 14): Double {
        if (v.size < p + 1) return 50.0
        val d = v.zipWithNext { a, b -> b - a }.takeLast(p)
        val gain = d.filter { it > 0 }.sum() / p
        val loss = -d.filter { it < 0 }.sum() / p
        if (loss == 0.0) return if (gain == 0.0) 50.0 else 100.0
        return 100.0 - 100.0 / (1.0 + gain / loss)
    }
    private fun atr(c: List<Candle>, p: Int = 14): Double {
        val tr = c.drop(1).mapIndexed { i, b ->
            val prev = c[i]
            max(b.high - b.low, max(abs(b.high - prev.close), abs(b.low - prev.close)))
        }
        return tr.takeLast(p).average().takeIf { it.isFinite() && it > 0 } ?: (c.last().high - c.last().low)
    }
    private fun candlePattern(c: List<Candle>): String {
        if (c.size < 2) return "ข้อมูลไม่พอ"
        val a = c[c.lastIndex - 1]; val b = c.last()
        val body = abs(b.close - b.open).coerceAtLeast(1e-9)
        val range = (b.high - b.low).coerceAtLeast(1e-9)
        val lower = min(b.open, b.close) - b.low
        val upper = b.high - max(b.open, b.close)
        return when {
            b.close > b.open && a.close < a.open && b.close >= a.open && b.open <= a.close -> "Bullish Engulfing"
            b.close < b.open && a.close > a.open && b.open >= a.close && b.close <= a.open -> "Bearish Engulfing"
            lower > body * 2 && upper < body && body / range < .4 -> "Hammer"
            upper > body * 2 && lower < body && body / range < .4 -> "Shooting Star"
            b.close > b.open -> "แท่งเขียว"
            b.close < b.open -> "แท่งแดง"
            else -> "Doji"
        }
    }
    fun analyze(c: List<Candle>): Analysis {
        require(c.size >= 205) { "ต้องมีแท่งเทียนอย่างน้อย 205 แท่ง" }
        val closes = c.map { it.close }
        val price = closes.last()
        val e9 = ema(closes, 9); val e21 = ema(closes, 21); val e50 = ema(closes, 50); val e200 = ema(closes, 200)
        val r = rsi(closes); val a = atr(c)
        val macdLineSeries = emaSeries(closes, 12).zip(emaSeries(closes, 26)) { f, s -> f - s }
        val macd = macdLineSeries.last()
        val macdSig = ema(macdLineSeries.takeLast(35), 9)
        val last20 = closes.takeLast(20); val mean = last20.average()
        val sd = sqrt(last20.sumOf { (it - mean) * (it - mean) } / last20.size)
        val bbU = mean + 2 * sd; val bbL = mean - 2 * sd
        val vwapWindow = c.takeLast(20)
        val vwapDen = vwapWindow.sumOf { it.volume }.coerceAtLeast(1e-9)
        val vwap = if (vwapWindow.sumOf { it.volume } > 0.0) vwapWindow.sumOf { ((it.high + it.low + it.close) / 3.0) * it.volume } / vwapDen else vwapWindow.map { (it.high + it.low + it.close) / 3.0 }.average()
        val recent = c.takeLast(30)
        val support = recent.minOf { it.low }; val resistance = recent.maxOf { it.high }
        val avgVol = c.takeLast(21).dropLast(1).map { it.volume }.average().coerceAtLeast(1e-9)
        val volState = if (c.last().volume > avgVol * 1.5) "Volume สูงกว่าค่าเฉลี่ย" else "Volume ปกติ/ต่ำ"
        val pattern = candlePattern(c)
        val structure = when {
            c.last().close > c.takeLast(10).dropLast(1).maxOf { it.high } -> "Break of Structure ขึ้น (BOS)"
            c.last().close < c.takeLast(10).dropLast(1).minOf { it.low } -> "Break of Structure ลง (BOS)"
            c.last().low < c[c.lastIndex - 1].low && c.last().close > c[c.lastIndex - 1].close -> "อาจเกิด Liquidity Sweep ฝั่งขาย"
            c.last().high > c[c.lastIndex - 1].high && c.last().close < c[c.lastIndex - 1].close -> "อาจเกิด Liquidity Sweep ฝั่งซื้อ"
            else -> "ยังไม่พบ BOS ชัดเจน"
        }
        val bull = mutableListOf<String>(); val bear = mutableListOf<String>()
        if (price > e9) bull += "ราคาอยู่เหนือ EMA9" else bear += "ราคาอยู่ใต้ EMA9"
        if (e9 > e21) bull += "EMA9 > EMA21" else bear += "EMA9 < EMA21"
        if (e21 > e50) bull += "EMA21 > EMA50" else bear += "EMA21 < EMA50"
        if (e50 > e200) bull += "แนวโน้มใหญ่เหนือ EMA200" else bear += "แนวโน้มใหญ่ใต้ EMA200"
        if (r in 52.0..70.0) bull += "RSI สนับสนุนแรงซื้อ" else if (r in 30.0..48.0) bear += "RSI สนับสนุนแรงขาย"
        if (macd > macdSig) bull += "MACD อยู่เหนือ Signal" else bear += "MACD อยู่ใต้ Signal"
        if (price > vwap) bull += "ราคาเหนือ VWAP" else bear += "ราคาใต้ VWAP"
        if (c.last().volume > avgVol * 1.5 && c.last().close > c.last().open) bull += "แท่งเขียวมี Volume เพิ่ม" 
        if (c.last().volume > avgVol * 1.5 && c.last().close < c.last().open) bear += "แท่งแดงมี Volume เพิ่ม"
        if (pattern == "Bullish Engulfing" || pattern == "Hammer") bull += "รูปแบบแท่งเทียนฝั่งซื้อ"
        if (pattern == "Bearish Engulfing" || pattern == "Shooting Star") bear += "รูปแบบแท่งเทียนฝั่งขาย"
        if (structure.contains("ขึ้น")) bull += structure
        if (structure.contains("ลง")) bear += structure
        val raw = bull.size - bear.size
        val score = (50 + raw * 6).coerceIn(0, 100)
        val signal = when { score >= 80 -> "BUY"; score <= 20 -> "SELL"; else -> "WAIT" }
        val distance = max(a * 1.5, price * 0.001)
        val direction = if (signal == "SELL") -1.0 else 1.0
        val stop = when (signal) { "BUY" -> price - distance; "SELL" -> price + distance; else -> price }
        val reasons = when (signal) { "BUY" -> bull.take(6); "SELL" -> bear.take(6); else -> (bull + bear).take(6) }
        return Analysis(signal, score, reasons, price, stop,
            price + direction * distance, price + direction * distance * 2, price + direction * distance * 3,
            e9, e21, e50, e200, r, macd, macdSig, a, bbU, bbL, vwap,
            if (e50 > e200) "ขาขึ้น" else "ขาลง/ยังไม่ยืนยัน", pattern, support, resistance,
            volState, structure, "1:2 / 1:3 เป้าหมายตาม ATR")
    }

    // Educational walk-forward simulation; signals are evaluated only on closed candles.
    fun backtest(c: List<Candle>): BacktestStats {
        if (c.size < 230) return BacktestStats(0, 0, 0, 0.0, 0.0, 0.0)
        var wins = 0; var losses = 0; var grossWin = 0.0; var grossLoss = 0.0
        var equity = 0.0; var peak = 0.0; var maxDd = 0.0
        for (i in 205 until c.size - 4) {
            val window = c.subList(0, i)
            val a = runCatching { analyze(window) }.getOrNull() ?: continue
            if (a.signal == "WAIT") continue
            val entry = c[i].close
            val stopDist = abs(a.entry - a.stop)
            val tp = if (a.signal == "BUY") entry + stopDist * 2 else entry - stopDist * 2
            val future = c.subList(i + 1, min(c.size, i + 5))
            val won = future.any { if (a.signal == "BUY") it.high >= tp else it.low <= tp }
            val lost = future.any { if (a.signal == "BUY") it.low <= (entry - stopDist) else it.high >= (entry + stopDist) }
            if (won && !lost) { wins++; grossWin += 2.0; equity += 2.0 }
            else if (lost) { losses++; grossLoss += 1.0; equity -= 1.0 }
            peak = max(peak, equity); maxDd = max(maxDd, peak - equity)
        }
        val n = wins + losses
        return BacktestStats(n, wins, losses, if (n == 0) 0.0 else wins * 100.0 / n,
            if (grossLoss == 0.0) grossWin else grossWin / grossLoss, maxDd)
    }
}

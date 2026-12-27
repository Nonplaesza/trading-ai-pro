package com.example.btcfuturesai

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private val Bg = Color(0xFF0B1220)
private val Panel = Color(0xFF131E30)
private val Green = Color(0xFF20C997)
private val Red = Color(0xFFFF6577)
private val Gold = Color(0xFFFFC857)
private val Muted = Color(0xFF9AA9BD)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("trading_signals", "Trading AI Pro signals", NotificationManager.IMPORTANCE_DEFAULT))
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Green, background = Bg, surface = Panel)) { TradingApp(this) } }
    }
    fun notifySignal(asset: String, signal: String, score: Int, entry: Double) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(this, "trading_signals")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$asset M5 · $signal · $score/100")
            .setContentText("แท่งปิดยืนยันแล้ว · ราคา ${fmt(entry)}")
            .setAutoCancel(true).build()
        getSystemService(NotificationManager::class.java).notify(if (asset == "GOLD") 10 else 20, n)
    }
}

@Composable
private fun TradingApp(activity: MainActivity) {
    val prefs = remember { activity.getSharedPreferences("trading_ai_pro", android.content.Context.MODE_PRIVATE) }
    var asset by remember { mutableStateOf("GOLD") }
    var apiKey by remember { mutableStateOf(prefs.getString("twelve_key", "") ?: "") }
    var showSettings by remember { mutableStateOf(false) }
    var notify by remember { mutableStateOf(true) }
    var goldAnalysis by remember { mutableStateOf<Analysis?>(null) }
    var btcAnalysis by remember { mutableStateOf<Analysis?>(null) }
    var goldCandles by remember { mutableStateOf<List<Candle>>(emptyList()) }
    var btcCandles by remember { mutableStateOf<List<Candle>>(emptyList()) }
    var goldStatus by remember { mutableStateOf("ยังไม่ได้เชื่อมต่อ") }
    var btcStatus by remember { mutableStateOf("กำลังเชื่อมต่อ Binance Futures…") }
    var extras by remember { mutableStateOf(ExtraMarketData()) }
    var lastGoldSignal by remember { mutableStateOf("") }
    var lastBtcSignal by remember { mutableStateOf("") }
    var updated by remember { mutableStateOf("—") }
    var journal by remember { mutableStateOf(prefs.getString("journal_entries", "") ?: "") }
    var balance by remember { mutableStateOf("1000") }
    var riskPct by remember { mutableStateOf("1") }

    LaunchedEffect(apiKey) {
        while (isActive) {
            try {
                val c = MarketData.btc("5m")
                val a = TechnicalAnalyzer.analyze(c)
                btcCandles = c; btcAnalysis = a; btcStatus = "เชื่อมต่อ Binance USDⓈ-M สำเร็จ"
                if (a.signal != "WAIT" && a.signal != lastBtcSignal) {
                    if (notify) activity.notifySignal("BTCUSDT", a.signal, a.score, a.entry)
                    val line = "${SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())} · BTCUSDT · ${a.signal} · ${a.score}/100 · ${fmt(a.entry)}"
                    journal = (line + "\n" + journal).take(4500)
                    prefs.edit().putString("journal_entries", journal).apply()
                }
                lastBtcSignal = a.signal
                extras = MarketData.btcExtras()
            } catch (e: Exception) { btcStatus = "BTC: ${e.message ?: "เชื่อมต่อไม่สำเร็จ"}" }
            if (apiKey.isNotBlank()) {
                try {
                    val c = MarketData.gold(apiKey)
                    val a = TechnicalAnalyzer.analyze(c)
                    goldCandles = c; goldAnalysis = a; goldStatus = "เชื่อมต่อ XAU/USD ผ่าน Twelve Data สำเร็จ"
                    if (a.signal != "WAIT" && a.signal != lastGoldSignal) {
                        if (notify) activity.notifySignal("XAUUSD", a.signal, a.score, a.entry)
                        val line = "${SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())} · XAUUSD · ${a.signal} · ${a.score}/100 · ${fmt(a.entry)}"
                        journal = (line + "\n" + journal).take(4500)
                        prefs.edit().putString("journal_entries", journal).apply()
                    }
                    lastGoldSignal = a.signal
                } catch (e: Exception) { goldStatus = "GOLD: ${e.message ?: "เชื่อมต่อไม่สำเร็จ"}" }
            } else goldStatus = "ต้องใส่ Twelve Data API Key ในตั้งค่า"
            updated = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date())
            delay(20_000)
        }
    }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("TRADING AI PRO", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text("แยกตลาด · M5 · Closed-candle signals", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { showSettings = !showSettings }) { Text(if (showSettings) "กลับกราฟ" else "ตั้งค่า") }
            }
            if (showSettings) {
                SettingsPanel(apiKey, { apiKey = it; prefs.edit().putString("twelve_key", it).apply() }, balance, { balance = it }, riskPct, { riskPct = it })
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarketTab("GOLD · XAUUSD", asset == "GOLD", Modifier.weight(1f)) { asset = "GOLD" }
                    MarketTab("BTC · BTCUSDT", asset == "BTC", Modifier.weight(1f)) { asset = "BTC" }
                }
                val a = if (asset == "GOLD") goldAnalysis else btcAnalysis
                val candles = if (asset == "GOLD") goldCandles else btcCandles
                val status = if (asset == "GOLD") goldStatus else btcStatus
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SignalCard(asset, a)
                    ChartCard(asset, candles, a)
                    PlanCard(a, balance, riskPct)
                    IndicatorCard(a)
                    StructureCard(a, candles)
                    if (asset == "BTC") FuturesCard(extras)
                    BacktestCard(candles)
                    JournalCard(journal) { journal = ""; prefs.edit().remove("journal_entries").apply() }
                    AlertCard(status, updated, notify) { notify = it }
                    NewsCard(asset)
                    Text("คำเตือน: คะแนน 80/100 เป็นคะแนนรวมของเงื่อนไข ไม่ใช่โอกาสชนะ 80% สัญญาณเป็นข้อมูลเพื่อศึกษา ต้องทดสอบย้อนหลัง/ทดลองก่อนใช้เงินจริง แอปไม่ส่งคำสั่งซื้อขาย และไม่มีการรับประกันกำไร", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable private fun MarketTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier, colors = ButtonDefaults.buttonColors(containerColor = if (selected) Color(0xFF1B765F) else Panel), shape = RoundedCornerShape(12.dp)) { Text(label, color = Color.White) }
}

@Composable private fun SignalCard(asset: String, a: Analysis?) {
    val color = when (a?.signal) { "BUY" -> Green; "SELL" -> Red; else -> Gold }
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (asset == "GOLD") "GOLD · XAU/USD" else "BTCUSDT · Binance Futures", color = Color.White, fontWeight = FontWeight.Bold)
                Text("5 MIN", color = Muted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(a?.signal ?: "WAIT", color = color, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
                Column(horizontalAlignment = Alignment.End) {
                    Text("${a?.score ?: 0}/100", color = color, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Signal score · ไม่ใช่ Win rate", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("ราคา ${a?.entry?.let(::fmt) ?: "รอข้อมูล"}  ·  แนวโน้ม ${a?.trend ?: "—"}", color = Color.White)
            Text("เหตุผลของสัญญาณ", color = Muted, style = MaterialTheme.typography.labelMedium)
            (a?.reasons ?: listOf("กำลังรอข้อมูลแท่งเทียนที่ปิดแล้ว")).forEach { Text("• $it", color = Color.White, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable private fun ChartCard(asset: String, candles: List<Candle>, a: Analysis?) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("กราฟแท่งเทียน · M5", color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (candles.isEmpty()) "NO DATA" else "${candles.size} bars", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            if (candles.size >= 20) CandleChart(candles.takeLast(65), a) else Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) { Text("รอข้อมูลกราฟ", color = Muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend("แท่งขึ้น", Green); Legend("แท่งลง", Red); Legend("EMA9", Gold); Legend("EMA21", Color(0xFF65A9FF))
            }
            if (a != null) {
                Text("ENTRY ${fmt(a.entry)}  ·  SL ${fmt(a.stop)}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                Text("TP1 ${fmt(a.tp1)}  ·  TP2 ${fmt(a.tp2)}  ·  TP3 ${fmt(a.tp3)}", color = Green, style = MaterialTheme.typography.labelSmall)
                Text("S ${fmt(a.support)}  ·  R ${fmt(a.resistance)}  ·  VWAP ${fmt(a.vwap)}", color = Muted, style = MaterialTheme.typography.labelSmall)
            } else Text("รอข้อมูลสัญญาณที่ยืนยันแล้ว", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable private fun CandleChart(candles: List<Candle>, a: Analysis?) {
    Canvas(Modifier.fillMaxWidth().height(230.dp).background(Color(0xFF0A101B), RoundedCornerShape(8.dp))) {
        val left = 8f; val right = size.width - 8f; val top = 10f; val bottom = size.height - 10f
        val hi = candles.maxOf { it.high }; val lo = candles.minOf { it.low }; val span = (hi - lo).coerceAtLeast(1e-9)
        fun y(p: Double) = bottom - ((p - lo) / span).toFloat() * (bottom - top)
        repeat(5) { i ->
            val yy = top + (bottom - top) * i / 4f
            drawLine(Color(0xFF263348), Offset(left, yy), Offset(right, yy), 1f)
        }
        val step = (right - left) / candles.size
        val bodyW = (step * .58f).coerceAtLeast(2f)
        candles.forEachIndexed { i, c ->
            val x = left + step * (i + .5f)
            val color = if (c.close >= c.open) Green else Red
            drawLine(color, Offset(x, y(c.high)), Offset(x, y(c.low)), 1.2f, cap = StrokeCap.Round)
            val y1 = y(max(c.open, c.close)); val y2 = y(min(c.open, c.close))
            drawRect(color, Offset(x - bodyW / 2, y1), androidx.compose.ui.geometry.Size(bodyW, (y2 - y1).coerceAtLeast(2f)))
        }
        fun drawEma(period: Int, color: Color) {
            val values = candles.map { it.close }
            val k = 2.0 / (period + 1.0)
            var e = values.first()
            val pts = values.mapIndexed { i, v -> if (i > 0) e = v * k + e * (1 - k); Offset(left + step * (i + .5f), y(e)) }
            pts.zipWithNext().forEach { (p1, p2) -> drawLine(color, p1, p2, 1.5f) }
        }
        drawEma(9, Gold); drawEma(21, Color(0xFF65A9FF))
        a?.let { analysis ->
            val levels = listOf(
                analysis.entry to Color.White, analysis.stop to Red,
                analysis.tp1 to Green, analysis.tp2 to Green.copy(alpha = .75f),
                analysis.tp3 to Green.copy(alpha = .55f),
                analysis.support to Color(0xFF65A9FF), analysis.resistance to Color(0xFFFF9F43),
                analysis.vwap to Color(0xFFB388FF), analysis.bbUpper to Color(0xFF52647D),
                analysis.bbLower to Color(0xFF52647D)
            )
            levels.forEach { (price, color) -> if (price in lo..hi) drawLine(color.copy(alpha = .8f), Offset(left, y(price)), Offset(right, y(price)), 1.1f) }
        }
    }
}

@Composable private fun Legend(label: String, color: Color) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Box(Modifier.size(7.dp).background(color, RoundedCornerShape(4.dp))); Text(label, color = Muted, style = MaterialTheme.typography.labelSmall) } }

@Composable private fun PlanCard(a: Analysis?, balance: String, riskPct: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("TRADE PLAN · คำนวณจาก ATR", color = Color.White, fontWeight = FontWeight.Bold)
            PriceRow("Entry", a?.entry); PriceRow("Stop Loss", a?.stop, Red); PriceRow("Take Profit 1", a?.tp1, Green); PriceRow("Take Profit 2", a?.tp2, Green); PriceRow("Take Profit 3", a?.tp3, Green)
            PriceRow("Support", a?.support); PriceRow("Resistance", a?.resistance)
            Text("Risk/Reward เป้าหมายประมาณ 1:1 / 1:2 / 1:3 (ก่อนค่าธรรมเนียมและ slippage)", color = Muted, style = MaterialTheme.typography.bodySmall)
            val bal = balance.toDoubleOrNull(); val rp = riskPct.toDoubleOrNull()
            val riskCash = if (bal != null && rp != null) bal * rp / 100.0 else null
            val distance = if (a != null) kotlin.math.abs(a.entry - a.stop) else 0.0
            Text("เงินที่ยอมเสี่ยง: ${riskCash?.let(::fmt) ?: "—"} (หน่วยตามเงินทุนที่กรอก)", color = Color.White)
            Text("ขนาดหน่วยโดยประมาณ = เงินเสี่ยง ÷ ระยะ Entry ถึง SL: ${if (riskCash != null && distance > 0) fmt(riskCash / distance) else "—"}", color = Muted, style = MaterialTheme.typography.bodySmall)
            Text("ตัวเลขนี้ยังไม่ใช่ Lot ของโบรกเกอร์ ต้องตั้งค่า Contract Size / Tick Value ก่อนใช้จริง", color = Gold, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun PriceRow(label: String, value: Double?, color: Color = Color.White) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = Muted); Text(value?.let(::fmt) ?: "—", color = color, fontWeight = FontWeight.SemiBold) }
}

@Composable private fun IndicatorCard(a: Analysis?) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("INDICATORS", color = Color.White, fontWeight = FontWeight.Bold)
            DataRow("EMA 9 / 21", a?.let { "${fmt(it.ema9)} / ${fmt(it.ema21)}" } ?: "—")
            DataRow("EMA 50 / 200", a?.let { "${fmt(it.ema50)} / ${fmt(it.ema200)}" } ?: "—")
            DataRow("RSI 14", a?.let { "%.1f".format(it.rsi) } ?: "—")
            DataRow("MACD / Signal", a?.let { "${fmt(it.macd)} / ${fmt(it.macdSignal)}" } ?: "—")
            DataRow("Bollinger Upper / Lower", a?.let { "${fmt(it.bbUpper)} / ${fmt(it.bbLower)}" } ?: "—")
            DataRow("ATR 14", a?.let { fmt(it.atr) } ?: "—")
            DataRow("VWAP", a?.let { fmt(it.vwap) } ?: "—")
            DataRow("Volume", a?.volumeState ?: "—")
            DataRow("Candle Pattern", a?.pattern ?: "—")
        }
    }
}

@Composable private fun StructureCard(a: Analysis?, candles: List<Candle>) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("MARKET STRUCTURE · SMC", color = Color.White, fontWeight = FontWeight.Bold)
            DataRow("BOS / Liquidity", a?.structure ?: "—")
            DataRow("Supply / Demand", "ดูจากแนวต้านและแนวรับย้อนหลัง 30 แท่ง")
            DataRow("FVG", if (candles.size >= 3) fvgLabel(candles) else "—")
            DataRow("No Trade Zone", if (a != null && a.score in 35..65) "WAIT · คะแนนยังไม่ชัด" else "ประเมินจากคะแนน/ความผันผวน")
            Text("SMC เป็นการประมาณจาก OHLCV ไม่ใช่ข้อมูล Order Book/Institutional flow จริง", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
private fun fvgLabel(c: List<Candle>): String {
    val x = c.takeLast(3)
    return when { x[2].low > x[0].high -> "Bullish FVG โดยประมาณ"; x[2].high < x[0].low -> "Bearish FVG โดยประมาณ"; else -> "ไม่พบ FVG 3 แท่งล่าสุด" }
}

@Composable private fun FuturesCard(x: ExtraMarketData) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("BTC FUTURES DATA", color = Color.White, fontWeight = FontWeight.Bold)
            DataRow("Funding Rate", x.fundingRate)
            DataRow("Open Interest", x.openInterest)
            DataRow("Long/Short Account Ratio", x.longShort)
            Text("ค่า Funding และ OI เป็นข้อมูลประกอบ ไม่ใช่สัญญาณเข้าเดี่ยว ๆ", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun BacktestCard(candles: List<Candle>) {
    val stats = remember(candles) { if (candles.size > 230) TechnicalAnalyzer.backtest(candles) else null }
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("BACKTEST · ข้อมูลที่โหลดอยู่", color = Color.White, fontWeight = FontWeight.Bold)
            DataRow("จำนวนเทรดจำลอง", stats?.trades?.toString() ?: "ข้อมูลไม่พอ")
            DataRow("Win / Loss", stats?.let { "${it.wins} / ${it.losses}" } ?: "—")
            DataRow("Win Rate", stats?.let { "%.1f%%".format(it.winRate) } ?: "—")
            DataRow("Profit Factor", stats?.let { "%.2f".format(it.profitFactor) } ?: "—")
            DataRow("Max Drawdown (R)", stats?.let { "%.2f".format(it.maxDrawdown) } ?: "—")
            Text("เป็น backtest เบื้องต้นบนข้อมูลล่าสุดเท่านั้น ยังไม่รวมค่าธรรมเนียม funding slippage และไม่ใช่ผลทดสอบระยะยาว", color = Gold, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun AlertCard(status: String, updated: String, notify: Boolean, onNotify: (Boolean) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("CONNECTION & ALERT", color = Color.White, fontWeight = FontWeight.Bold)
            Text(status, color = if (status.contains("สำเร็จ")) Green else Gold, style = MaterialTheme.typography.bodySmall)
            DataRow("อัปเดตล่าสุด", updated)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("แจ้งเตือนเมื่อสัญญาณเปลี่ยน", color = Color.White); Switch(checked = notify, onCheckedChange = onNotify) }
        }
    }
}


@Composable private fun JournalCard(entries: String, onClear: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SIGNAL JOURNAL · ประวัติสัญญาณ", color = Color.White, fontWeight = FontWeight.Bold)
                TextButton(onClick = onClear) { Text("ล้าง") }
            }
            if (entries.isBlank()) Text("ยังไม่มีสัญญาณ BUY/SELL ที่ผ่านเกณฑ์", color = Muted, style = MaterialTheme.typography.bodySmall)
            else entries.lines().take(12).forEach { Text(it, color = Color.White, style = MaterialTheme.typography.bodySmall) }
            Text("บันทึกเฉพาะสัญญาณที่ผ่านเกณฑ์ ไม่ใช่ประวัติคำสั่งซื้อขายหรือกำไรขาดทุนจริง", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun NewsCard(asset: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("NEWS RISK FILTER", color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (asset == "GOLD") "ควรตรวจ CPI, PCE, NFP, FOMC, ดอลลาร์ และผลตอบแทนพันธบัตรก่อนเข้าเทรด" else "ควรตรวจ FOMC, CPI, ETF flow, ข่าว exchange, regulation และ funding ก่อนเข้าเทรด", color = Color.White, style = MaterialTheme.typography.bodySmall)
            Text("เวอร์ชันนี้ยังไม่ดึงปฏิทินข่าวสดอัตโนมัติ จึงไม่แสดงข่าวปลอมหรือสร้างเวลาเหตุการณ์ขึ้นเอง", color = Gold, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun SettingsPanel(apiKey: String, onKey: (String) -> Unit, balance: String, onBalance: (String) -> Unit, risk: String, onRisk: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ตั้งค่าแหล่งข้อมูลและความเสี่ยง", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text("GOLD XAU/USD · Twelve Data API Key", color = Muted)
        OutlinedTextField(value = apiKey, onValueChange = onKey, modifier = Modifier.fillMaxWidth(), label = { Text("Twelve Data API Key") }, singleLine = true)
        Text("สร้าง API Key จากเว็บไซต์ twelvedata.com แล้วใส่ที่นี่ ข้อมูลทองในเวอร์ชันนี้มาจาก Twelve Data ไม่ได้อ่านราคาจากแอป IUX/MT5 โดยตรง", color = Gold, style = MaterialTheme.typography.bodySmall)
        Divider(color = Color(0xFF304057))
        Text("Risk Management", color = Color.White, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = balance, onValueChange = onBalance, label = { Text("เงินทุนอ้างอิง (เช่น 1000)") }, singleLine = true)
        OutlinedTextField(value = risk, onValueChange = onRisk, label = { Text("ความเสี่ยงต่อครั้ง (%) แนะนำเริ่ม 1") }, singleLine = true)
        Text("การคำนวณขนาดหน่วยเป็นค่าประมาณ ยังต้องใส่ contract size/tick value ของโบรกเกอร์ก่อนแปลงเป็น Lot จริง", color = Muted, style = MaterialTheme.typography.bodySmall)
        Text("การเชื่อมต่อใช้ Android Native HttpURLConnection จึงไม่ใช้ browser fetch และไม่ติด CORS แบบเว็บ", color = Green, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun DataRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = Muted, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(8.dp))
        Text(value, color = Color.White, modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
    }
}

private fun fmt(v: Double): String = DecimalFormat("#,##0.00####").format(v)

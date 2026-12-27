package com.example.btcfuturesai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MarketData {
    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000; readTimeout = 12000; requestMethod = "GET"
            setRequestProperty("User-Agent", "TradingAIPro-Android/1.0")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("HTTP $code: ${body.take(160)}")
            return body
        } finally { conn.disconnect() }
    }
    suspend fun btc(interval: String = "5m"): List<Candle> = withContext(Dispatchers.IO) {
        val arr = JSONArray(get("https://fapi.binance.com/fapi/v1/klines?symbol=BTCUSDT&interval=$interval&limit=300"))
        val all = (0 until arr.length()).map { i ->
            val x = arr.getJSONArray(i)
            Candle(x.getLong(0), x.getString(1).toDouble(), x.getString(2).toDouble(),
                x.getString(3).toDouble(), x.getString(4).toDouble(), x.getString(5).toDouble())
        }
        all.dropLast(1)
    }
    suspend fun gold(apiKey: String): List<Candle> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "กรุณาใส่ Twelve Data API Key ในตั้งค่า เพื่อดึง XAU/USD" }
        val body = get("https://api.twelvedata.com/time_series?symbol=XAU/USD&interval=5min&outputsize=300&apikey=$apiKey")
        val json = JSONObject(body)
        if (json.has("status") && json.optString("status") == "error") error(json.optString("message", "Gold API error"))
        val values = json.getJSONArray("values")
        val all = (0 until values.length()).map { i ->
            val x = values.getJSONObject(i)
            val time = runCatching { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).parse(x.getString("datetime"))!!.time }.getOrDefault(0L)
            Candle(time, x.getString("open").toDouble(), x.getString("high").toDouble(), x.getString("low").toDouble(), x.getString("close").toDouble(), x.optString("volume", "0").toDoubleOrNull() ?: 0.0)
        }.reversed()
        all.dropLast(1)
    }
    suspend fun btcExtras(): ExtraMarketData = withContext(Dispatchers.IO) {
        val funding = runCatching { JSONObject(get("https://fapi.binance.com/fapi/v1/premiumIndex?symbol=BTCUSDT")).optString("lastFundingRate") }.getOrNull()
        val oi = runCatching { JSONObject(get("https://fapi.binance.com/fapi/v1/openInterest?symbol=BTCUSDT")).optString("openInterest") }.getOrNull()
        val ls = runCatching {
            val a = JSONArray(get("https://fapi.binance.com/futures/data/globalLongShortAccountRatio?symbol=BTCUSDT&period=5m&limit=1"))
            if (a.length() > 0) a.getJSONObject(0).optString("longShortRatio") else null
        }.getOrNull()
        ExtraMarketData(funding ?: "ไม่พร้อมใช้งาน", oi ?: "ไม่พร้อมใช้งาน", ls ?: "ไม่พร้อมใช้งาน")
    }
}

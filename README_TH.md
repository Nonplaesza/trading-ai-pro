# TRADING AI PRO — Android (GOLD + BTC แยกกราฟ)

โปรเจกต์ Android Kotlin + Jetpack Compose ที่ต่อยอดจาก `BTC_Futures_AI_5M_Android_Source.zip`

## ความสามารถในรุ่นนี้
- แยกหน้ากราฟ GOLD XAU/USD และ BTCUSDT Futures
- กราฟแท่งเทียน M5 พร้อม EMA 9/21
- วิเคราะห์เฉพาะแท่งที่ปิดแล้ว เพื่อลด repaint
- Signal score 0–100: BUY เมื่อคะแนน >= 80, SELL เมื่อ <= 20, ที่เหลือ WAIT
- Entry, SL, TP1/TP2/TP3 จาก ATR (เป็นระดับจำลองเพื่อวางแผน)
- EMA 9/21/50/200, RSI, MACD, Bollinger Bands, ATR, VWAP, Volume
- แนวรับ/แนวต้าน, candle pattern, BOS/liquidity sweep/FVG แบบประมาณจาก OHLCV
- BTC Futures: Funding Rate, Open Interest, Global Long/Short Account Ratio
- Backtest เบื้องต้นบนแท่งข้อมูลล่าสุด
- Risk calculator แบบเงินเสี่ยง/ระยะ SL (ยังไม่ใช่ Lot ของโบรกเกอร์)
- Android notification เมื่อสัญญาณเปลี่ยน
- ใช้ `HttpURLConnection` จาก Android Native ไม่ใช้ browser JavaScript fetch จึงไม่ติด CORS แบบเว็บ

## แหล่งข้อมูล
### BTCUSDT
ใช้ Binance USDⓈ-M Futures REST API:
- Klines: `https://fapi.binance.com/fapi/v1/klines`
- Funding/Mark: `https://fapi.binance.com/fapi/v1/premiumIndex`
- Open Interest: `https://fapi.binance.com/fapi/v1/openInterest`
- Long/Short: `https://fapi.binance.com/futures/data/globalLongShortAccountRatio`

### GOLD XAU/USD
รุ่นนี้ใช้ Twelve Data API สำหรับ XAU/USD timeframe 5min ต้องสร้าง API key จาก Twelve Data แล้วใส่ในเมนู **ตั้งค่า** ภายในแอป

**ข้อจำกัดสำคัญ:** แอปนี้ยังไม่ได้อ่านราคาจากแอป IUX/MT5 โดยตรง การอ่านราคา/บัญชี IUX ต้องมีช่องทางเชื่อมต่อจากโบรกเกอร์หรือ MT5 bridge ที่ได้รับอนุญาต ไม่สามารถอ่านข้อมูลจากแอป MT5 อีกแอปหนึ่งโดยอัตโนมัติ

## สร้าง APK ผ่าน GitHub ด้วยมือถือ Android
1. แตก ZIP นี้
2. เปิด repository เดิม `Nonplaesza/btc-futures-ai-5m` บน GitHub
3. อัปโหลด **เนื้อหาทั้งหมดภายในโฟลเดอร์ `BTC_Futures_AI_5M`** ไปไว้ที่ root ของ repository (ต้องเห็น `app`, `build.gradle.kts`, `settings.gradle.kts`, `.github` ที่หน้าแรก repo)
4. กด Commit changes
5. เปิดแท็บ **Actions** ใน GitHub แล้วเลือก workflow **Build Android APK**
6. รอให้ workflow เป็นสีเขียว แล้วเปิดรายการ run ล่าสุด
7. เลื่อนลงส่วน **Artifacts** แล้วดาวน์โหลด `trading-ai-pro-debug-apk`
8. แตก ZIP artifact แล้วติดตั้ง `app-debug.apk` บน Android (อนุญาตติดตั้งจากแหล่งนี้เมื่อ Android ถาม)

## การตั้งค่าหลังติดตั้ง
1. เปิดแอป เลือก GOLD หรือ BTC เพื่อดูกราฟแยกกัน
2. ไปที่ **ตั้งค่า** แล้วใส่ Twelve Data API Key เพื่อเปิดข้อมูลทอง
3. ตั้งเงินทุนอ้างอิงและความเสี่ยงต่อครั้ง (ค่าเริ่มต้นแนะนำให้เริ่มศึกษา 1%)
4. อนุญาต Notification เพื่อรับการเตือน

## ข้อจำกัด/ความปลอดภัยที่ต้องทราบ
- Signal score เป็นคะแนนจากเงื่อนไข indicator ไม่ใช่ความน่าจะเป็นหรือ Win rate
- SMC/BOS/Liquidity/FVG เป็นการประมาณเชิงเทคนิคจาก OHLCV ไม่ใช่ข้อมูล order book หรือ institutional flow จริง
- News calendar สดยังไม่ได้เชื่อมต่อ รุ่นนี้แสดงรายการข่าวที่ควรตรวจ ไม่สร้างข่าว/เวลาเหตุการณ์ขึ้นเอง
- Backtest เป็นแบบเบื้องต้นบนข้อมูลที่โหลด ไม่รวม commission, funding, spread, slippage และไม่ใช่ผลทดสอบที่รับรองผล
- ราคา Entry/SL/TP เป็นค่าประเมินจากแท่งปิดและ ATR ไม่ใช่คำสั่งซื้อขาย
- Gold volume จากผู้ให้บริการอาจไม่มีหรือเป็นศูนย์ ทำให้ VWAP ใช้ค่า typical-price เฉลี่ยแทน
- ต้องตรวจสอบความถูกต้องของราคา, timezone, contract size, tick value, lot step และค่าธรรมเนียมของโบรกเกอร์ก่อนใช้เงินจริง
- แอปนี้ไม่ส่งคำสั่งซื้อขายอัตโนมัติ และไม่รับประกันกำไร

## Build requirements
- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Android compileSdk 35

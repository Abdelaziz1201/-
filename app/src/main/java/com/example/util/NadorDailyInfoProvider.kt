package com.example.util

import android.icu.util.Calendar as IcuCalendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone as IcuTimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class NadorWeatherInfo(
    val tempCelsius: Int,
    val feelsLikeCelsius: Int,
    val humidityPercent: Int,
    val windKmh: Int,
    val isDay: Boolean,
    val conditionAr: String,
    val conditionFr: String,
    val conditionEn: String,
    val isClearOrSunny: Boolean,
    val updatedAtMorocco: String
)

data class PrayerEntry(
    val nameAr: String,
    val nameFr: String,
    val nameEn: String,
    val hour: Int,
    val minute: Int
) {
    val formattedTime: String
        get() = String.format(Locale.US, "%02d:%02d", hour, minute)
}

data class NadorPrayerSchedule(
    val fajr: PrayerEntry,
    val sunrise: PrayerEntry,
    val dhuhr: PrayerEntry,
    val asr: PrayerEntry,
    val maghrib: PrayerEntry,
    val isha: PrayerEntry,
    val fromNetwork: Boolean = false,
    val hijriOverride: HijriDateInfo? = null
) {
    val allMainPrayers: List<PrayerEntry>
        get() = listOf(fajr, dhuhr, asr, maghrib, isha)

    val fullSchedule: List<PrayerEntry>
        get() = listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)
}

data class NextPrayerCountdown(
    val entry: PrayerEntry,
    val remainingText: String
)

data class HijriDateInfo(
    val day: Int,
    val monthIndex: Int,
    val monthNameAr: String,
    val monthNameFr: String,
    val monthNameEn: String,
    val year: Int
) {
    val formattedAr: String
        get() = "$day $monthNameAr $year هـ"

    val formattedFr: String
        get() = "$day $monthNameFr $year"

    val formattedEn: String
        get() = "$day $monthNameEn $year AH"
}

object NadorDailyInfoProvider {
    private const val NADOR_LAT = 35.1681
    private const val NADOR_LNG = -2.9335
    private const val MOROCCO_TZ_ID = "GMT"

    private val moroccoTz: TimeZone
        get() = TimeZone.getTimeZone(MOROCCO_TZ_ID)

    private val icuMoroccoTz: IcuTimeZone
        get() = IcuTimeZone.getTimeZone(MOROCCO_TZ_ID)

    private val hijriMonthsAr = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الثاني",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    private val hijriMonthsFr = listOf(
        "Mouharram", "Safar", "Rabia al awal", "Rabia ath-thani",
        "Joumada al oula", "Joumada ath-thania", "Rajab", "Chaabane",
        "Ramadan", "Chawwal", "Dhou al qi'da", "Dhou al hijja"
    )
    private val hijriMonthsEn = listOf(
        "Muharram", "Safar", "Rabi' I", "Rabi' II",
        "Jumada I", "Jumada II", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )

    fun currentTimeLabel(
        nowMillis: Long = System.currentTimeMillis(),
        includeSeconds: Boolean = true
    ): String {
        val pattern = if (includeSeconds) "HH:mm:ss" else "HH:mm"
        val fmt = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = moroccoTz
        }
        return fmt.format(Date(nowMillis))
    }

    fun moroccoDayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = moroccoTz
        }
        return fmt.format(Date(nowMillis))
    }

    fun currentMoroccoHour(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(moroccoTz).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun currentHijriDate(nowMillis: Long = System.currentTimeMillis()): HijriDateInfo {
        val cal = IslamicCalendar(icuMoroccoTz).apply {
            calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            timeInMillis = nowMillis
        }
        val day = cal.get(IcuCalendar.DAY_OF_MONTH)
        val monthIdx = cal.get(IcuCalendar.MONTH).coerceIn(0, 11)
        val year = cal.get(IcuCalendar.YEAR)
        return HijriDateInfo(
            day = day,
            monthIndex = monthIdx,
            monthNameAr = hijriMonthsAr[monthIdx],
            monthNameFr = hijriMonthsFr[monthIdx],
            monthNameEn = hijriMonthsEn[monthIdx],
            year = year
        )
    }

    fun gregorianDateLabel(
        locale: Locale = Locale("ar", "MA"),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val fmt = SimpleDateFormat("EEEE d MMMM yyyy", locale).apply {
            timeZone = moroccoTz
        }
        return fmt.format(Date(nowMillis))
    }

    fun greetingArabic(hourOfDay: Int = currentMoroccoHour()): String =
        when (hourOfDay) {
            in 5..11 -> "صباح النور"
            in 12..16 -> "طاب يومك"
            else -> "مساء النور"
        }

    fun isDaytimeGreeting(hourOfDay: Int = currentMoroccoHour()): Boolean =
        hourOfDay in 6..17

    fun nextPrayerCountdown(
        schedule: NadorPrayerSchedule,
        nowMillis: Long = System.currentTimeMillis()
    ): NextPrayerCountdown {
        val nowCal = Calendar.getInstance(moroccoTz).apply { timeInMillis = nowMillis }
        val candidates = schedule.allMainPrayers
        for (p in candidates) {
            val target = Calendar.getInstance(moroccoTz).apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, p.hour)
                set(Calendar.MINUTE, p.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (target.timeInMillis > nowCal.timeInMillis) {
                return NextPrayerCountdown(p, formatDurationHms(target.timeInMillis - nowCal.timeInMillis))
            }
        }
        val fajrTomorrow = Calendar.getInstance(moroccoTz).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, schedule.fajr.hour)
            set(Calendar.MINUTE, schedule.fajr.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return NextPrayerCountdown(
            entry = schedule.fajr,
            remainingText = formatDurationHms(fajrTomorrow.timeInMillis - nowCal.timeInMillis)
        )
    }

    private fun formatDurationHms(diffMs: Long): String {
        val totalSeconds = (diffMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    suspend fun fetchNadorWeather(
        lat: Double? = null,
        lng: Double? = null
    ): NadorWeatherInfo? = withContext(Dispatchers.IO) {
        val targetLat = lat ?: NADOR_LAT
        val targetLng = lng ?: NADOR_LNG
        runCatching {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast?latitude=$targetLat&longitude=$targetLng&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day&timezone=GMT"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(body).getJSONObject("current")
                val temp = current.getDouble("temperature_2m").roundToInt()
                val feelsLike = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
                val humidity = current.optInt("relative_humidity_2m", 0)
                val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
                val isDay = current.optInt("is_day", if (isDaytimeGreeting()) 1 else 0) == 1
                val code = current.optInt("weather_code", 0)
                val (ar, fr, en, clear) = mapWeatherCode(code, isDay)
                NadorWeatherInfo(
                    tempCelsius = temp,
                    feelsLikeCelsius = feelsLike,
                    humidityPercent = humidity,
                    windKmh = wind,
                    isDay = isDay,
                    conditionAr = ar,
                    conditionFr = fr,
                    conditionEn = en,
                    isClearOrSunny = clear,
                    updatedAtMorocco = currentTimeLabel(includeSeconds = false)
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun fetchNadorPrayerTimes(
        lat: Double? = null,
        lng: Double? = null
    ): NadorPrayerSchedule? = withContext(Dispatchers.IO) {
        val targetLat = lat ?: NADOR_LAT
        val targetLng = lng ?: NADOR_LNG
        runCatching {
            val url = URL(
                "https://api.aladhan.com/v1/timings?latitude=$targetLat&longitude=$targetLng&method=21&timezonestring=GMT"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val data = JSONObject(body).getJSONObject("data")
                val timings = data.getJSONObject("timings")
                val hijriObj = data.optJSONObject("date")?.optJSONObject("hijri")
                val parsedHijri = hijriObj?.let { h ->
                    val day = h.optString("day").toIntOrNull()
                    val year = h.optString("year").toIntOrNull()
                    val monthObj = h.optJSONObject("month")
                    val monthNum = monthObj?.optInt("number", 0) ?: 0
                    if (day != null && year != null && monthNum in 1..12) {
                        val idx = monthNum - 1
                        HijriDateInfo(
                            day = day,
                            monthIndex = idx,
                            monthNameAr = hijriMonthsAr[idx],
                            monthNameFr = hijriMonthsFr[idx],
                            monthNameEn = hijriMonthsEn[idx],
                            year = year
                        )
                    } else null
                }
                NadorPrayerSchedule(
                    fajr = parsePrayer("الفجر", "Fajr", "Fajr", timings.getString("Fajr")),
                    sunrise = parsePrayer("الشروق", "Lever", "Sunrise", timings.getString("Sunrise")),
                    dhuhr = parsePrayer("الظهر", "Dhuhr", "Dhuhr", timings.getString("Dhuhr")),
                    asr = parsePrayer("العصر", "Asr", "Asr", timings.getString("Asr")),
                    maghrib = parsePrayer("المغرب", "Maghrib", "Maghrib", timings.getString("Maghrib")),
                    isha = parsePrayer("العشاء", "Isha", "Isha", timings.getString("Isha")),
                    fromNetwork = true,
                    hijriOverride = parsedHijri
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun parsePrayer(ar: String, fr: String, en: String, raw: String): PrayerEntry {
        val clean = raw.trim().substringBefore(" ").substringBefore("(")
        val parts = clean.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return PrayerEntry(ar, fr, en, h, m)
    }

    private data class WeatherLabels(val ar: String, val fr: String, val en: String, val clear: Boolean)

    private fun mapWeatherCode(code: Int, isDay: Boolean): WeatherLabels = when (code) {
        0 -> WeatherLabels(
            if (isDay) "مشمس" else "صافي",
            if (isDay) "Ensoleillé" else "Dégagé",
            if (isDay) "Sunny" else "Clear",
            true
        )
        1, 2 -> WeatherLabels("صافي غالباً", "Peu nuageux", "Mostly clear", true)
        3 -> WeatherLabels("غائم", "Nuageux", "Cloudy", false)
        45, 48 -> WeatherLabels("ضباب", "Brouillard", "Fog", false)
        in 51..67, in 80..82 -> WeatherLabels("ممطر", "Pluvieux", "Rainy", false)
        in 71..77, 85, 86 -> WeatherLabels("مثلج", "Neige", "Snow", false)
        in 95..99 -> WeatherLabels("عاصفة", "Orage", "Storm", false)
        else -> WeatherLabels("معتدل", "Doux", "Mild", true)
    }

    /**
     * Offline astronomical calculation for Nador (35.1681 N, -2.9335 W) using Moroccan
     * Habous angles (Fajr 19 deg, Isha 17 deg) in Africa/Casablanca local time.
     */
    fun computeOfflineNadorPrayers(
        nowMillis: Long = System.currentTimeMillis(),
        lat: Double? = null,
        lng: Double? = null
    ): NadorPrayerSchedule {
        val useLat = lat ?: NADOR_LAT
        val useLng = lng ?: NADOR_LNG
        val cal = Calendar.getInstance(moroccoTz).apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzHours = moroccoTz.getOffset(nowMillis) / 3_600_000.0

        val jd = julianDate(year, month, day) - useLng / (15.0 * 24.0)
        val (decl, eqt) = sunPosition(jd)

        val dhuhrHour = fixHour(12.0 + tzHours - useLng / 15.0 - eqt)
        val sunriseAngle = 0.833
        val fajrHour = sunAngleTime(useLat, decl, dhuhrHour, 19.0, ccw = true)
        val sunriseHour = sunAngleTime(useLat, decl, dhuhrHour, sunriseAngle, ccw = true)
        val asrHour = asrTime(useLat, decl, dhuhrHour, factor = 1.0)
        val maghribHour = sunAngleTime(useLat, decl, dhuhrHour, sunriseAngle, ccw = false)
        val ishaHour = sunAngleTime(useLat, decl, dhuhrHour, 17.0, ccw = false)

        return NadorPrayerSchedule(
            fajr = hoursToEntry("الفجر", "Fajr", "Fajr", fajrHour),
            sunrise = hoursToEntry("الشروق", "Lever", "Sunrise", sunriseHour),
            dhuhr = hoursToEntry("الظهر", "Dhuhr", "Dhuhr", dhuhrHour + 2.0 / 60.0),
            asr = hoursToEntry("العصر", "Asr", "Asr", asrHour),
            maghrib = hoursToEntry("المغرب", "Maghrib", "Maghrib", maghribHour + 2.0 / 60.0),
            isha = hoursToEntry("العشاء", "Isha", "Isha", ishaHour),
            fromNetwork = false
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = asinDeg(sinDeg(e) * sinDeg(l))
        return decl to eqt
    }

    private fun sunAngleTime(lat: Double, decl: Double, midday: Double, angle: Double, ccw: Boolean): Double {
        val num = -sinDeg(angle) - sinDeg(decl) * sinDeg(lat)
        val den = cosDeg(decl) * cosDeg(lat)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        val t = acosDeg(ratio) / 15.0
        return midday + if (ccw) -t else t
    }

    private fun asrTime(lat: Double, decl: Double, midday: Double, factor: Double): Double {
        val angle = -atanDeg(1.0 / (factor + tanDeg(kotlin.math.abs(lat - decl))))
        return sunAngleTime(lat, decl, midday, angle, ccw = false)
    }

    private fun hoursToEntry(ar: String, fr: String, en: String, hours: Double): PrayerEntry {
        val fixed = fixHour(hours + 0.5 / 60.0)
        val h = floor(fixed).toInt().coerceIn(0, 23)
        val m = floor((fixed - h) * 60.0).toInt().coerceIn(0, 59)
        return PrayerEntry(ar, fr, en, h, m)
    }

    private fun fixAngle(a: Double): Double = (a % 360.0 + 360.0) % 360.0
    private fun fixHour(h: Double): Double = (h % 24.0 + 24.0) % 24.0
    private fun sinDeg(d: Double): Double = sin(Math.toRadians(d))
    private fun cosDeg(d: Double): Double = cos(Math.toRadians(d))
    private fun tanDeg(d: Double): Double = tan(Math.toRadians(d))
    private fun asinDeg(x: Double): Double = Math.toDegrees(asin(x))
    private fun acosDeg(x: Double): Double = Math.toDegrees(acos(x))
    private fun atanDeg(x: Double): Double = Math.toDegrees(atan(x))
    private fun atan2Deg(y: Double, x: Double): Double = Math.toDegrees(atan2(y, x))
}

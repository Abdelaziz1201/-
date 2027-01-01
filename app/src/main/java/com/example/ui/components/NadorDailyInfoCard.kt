package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.util.HijriDateInfo
import com.example.util.NadorDailyInfoProvider
import com.example.util.NadorPrayerSchedule
import com.example.util.NadorWeatherInfo
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun NadorDailyInfoCard(
    userLocation: GeoPoint? = null,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var weather by remember { mutableStateOf<NadorWeatherInfo?>(null) }
    var prayerSchedule by remember {
        mutableStateOf(
            NadorDailyInfoProvider.computeOfflineNadorPrayers(
                lat = userLocation?.latitude,
                lng = userLocation?.longitude
            )
        )
    }
    var showScheduleSheet by remember { mutableStateOf(false) }

    val locBucket = userLocation?.let {
        "${(it.latitude * 25).toInt()}_${(it.longitude * 25).toInt()}"
    } ?: "nador_default"
    val moroccoDayKey = NadorDailyInfoProvider.moroccoDayKey(nowMillis)

    // 1-second real-time ticker for live Morocco clock, greeting, date & prayer countdown
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Automatic periodic network sync every 10 minutes + immediate sync on location/day/manual refresh
    LaunchedEffect(refreshTrigger, locBucket, moroccoDayKey) {
        while (true) {
            isRefreshing = true
            val lat = userLocation?.latitude
            val lng = userLocation?.longitude
            val fetchedWeather = NadorDailyInfoProvider.fetchNadorWeather(lat, lng)
            if (fetchedWeather != null) weather = fetchedWeather
            val fetchedPrayers = NadorDailyInfoProvider.fetchNadorPrayerTimes(lat, lng)
            prayerSchedule = fetchedPrayers ?: NadorDailyInfoProvider.computeOfflineNadorPrayers(
                nowMillis = System.currentTimeMillis(),
                lat = lat,
                lng = lng
            )
            isRefreshing = false
            delay(600_000L) // auto-refresh every 10 minutes
        }
    }

    val localHijri = remember(moroccoDayKey) {
        NadorDailyInfoProvider.currentHijriDate(nowMillis)
    }
    val hijri = prayerSchedule.hijriOverride ?: localHijri
    val hijriLabel = when (lang) {
        AppLanguage.AR -> hijri.formattedAr
        AppLanguage.FR -> hijri.formattedFr
        AppLanguage.EN -> hijri.formattedEn
    }
    val liveClockText = remember(nowMillis / 1000L) {
        NadorDailyInfoProvider.currentTimeLabel(nowMillis, includeSeconds = true)
    }
    val nextPrayer = remember(prayerSchedule, nowMillis / 1000L) {
        NadorDailyInfoProvider.nextPrayerCountdown(prayerSchedule, nowMillis)
    }
    val dateLocale = when (lang) {
        AppLanguage.AR -> Locale("ar", "MA")
        AppLanguage.FR -> Locale.FRENCH
        AppLanguage.EN -> Locale.ENGLISH
    }
    val gregorianDate = remember(moroccoDayKey, lang) {
        NadorDailyInfoProvider.gregorianDateLabel(dateLocale, nowMillis)
    }
    val moroccoHour = NadorDailyInfoProvider.currentMoroccoHour(nowMillis)
    val isDayGreeting = NadorDailyInfoProvider.isDaytimeGreeting(moroccoHour)
    val greetingText = when (lang) {
        AppLanguage.AR -> NadorDailyInfoProvider.greetingArabic(moroccoHour)
        AppLanguage.FR -> if (isDayGreeting) "Bonjour" else "Bonsoir"
        AppLanguage.EN -> if (isDayGreeting) "Good day" else "Good evening"
    }
    val cityName = tr("الناظور", "Nador", "Nador")
    val primaryColor = MaterialTheme.colorScheme.primary

    val gradientBrush = remember(primaryColor) {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFC8102E),
                Color(0xFF8F0C21),
                Color(0xFF1A1A20)
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("nador_daily_info_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBrush)
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top Row: Greeting + Live Clock + Gregorian Date on Start, Weather + Refresh on End
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isDayGreeting) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = Color(0xFFFFE082),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = greetingText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier.testTag("daily_live_clock")
                        ) {
                            Text(
                                text = liveClockText,
                                style = MaterialTheme.typography.labelMedium.merge(
                                    TextStyle(fontFeatureSettings = "tnum")
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFFE082),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = "$gregorianDate • $cityName",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Weather badge (clickable to open live weather + prayer details)
                    Surface(
                        onClick = { showScheduleSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("daily_weather_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val isClear = weather?.isClearOrSunny != false
                            val isWeatherDay = weather?.isDay ?: isDayGreeting
                            Icon(
                                imageVector = when {
                                    isClear && isWeatherDay -> Icons.Rounded.WbSunny
                                    isClear -> Icons.Rounded.NightsStay
                                    else -> Icons.Rounded.Cloud
                                },
                                contentDescription = null,
                                tint = if (isClear) Color(0xFFFFE082) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = weather?.let { "${it.tempCelsius}°" } ?: "—°",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = weather?.let {
                                        when (lang) {
                                            AppLanguage.AR -> it.conditionAr
                                            AppLanguage.FR -> it.conditionFr
                                            AppLanguage.EN -> it.conditionEn
                                        }
                                    } ?: tr("جاري...", "Météo...", "Loading..."),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Manual Refresh button (48.dp touch target)
                    Surface(
                        onClick = {
                            if (!isRefreshing) refreshTrigger++
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("daily_info_refresh_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = tr("تحديث الطقس والمواقيت", "Actualiser météo et prières", "Refresh weather & prayer times"),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Row: Next Prayer Countdown pill + Hijri Calendar pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val prayerLabel = when (lang) {
                    AppLanguage.AR -> nextPrayer.entry.nameAr
                    AppLanguage.FR -> nextPrayer.entry.nameFr
                    AppLanguage.EN -> nextPrayer.entry.nameEn
                }
                Surface(
                    onClick = { showScheduleSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_prayer_pill")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = prayerLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = nextPrayer.entry.formattedTime,
                                style = MaterialTheme.typography.labelMedium.merge(
                                    TextStyle(fontFeatureSettings = "tnum")
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFFD54F)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("المتبقي", "Reste", "Remaining"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = nextPrayer.remainingText,
                                style = MaterialTheme.typography.labelMedium.merge(
                                    TextStyle(fontFeatureSettings = "tnum")
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showScheduleSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_hijri_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NightsStay,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = tr("التقويم الهجري", "Calendrier Hégire", "Hijri Calendar"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = hijriLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFE082),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showScheduleSheet) {
        NadorPrayerAndHijriSheet(
            hijriLabel = hijriLabel,
            gregorianDate = gregorianDate,
            liveClock = liveClockText,
            weather = weather,
            schedule = prayerSchedule,
            nextPrayerNameAr = nextPrayer.entry.nameAr,
            remainingText = nextPrayer.remainingText,
            onDismiss = { showScheduleSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NadorPrayerAndHijriSheet(
    hijriLabel: String,
    gregorianDate: String,
    liveClock: String,
    weather: NadorWeatherInfo?,
    schedule: NadorPrayerSchedule,
    nextPrayerNameAr: String,
    remainingText: String,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("الناظور الآن • $liveClock", "Nador • $liveClock", "Nador • $liveClock"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "$hijriLabel • $gregorianDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (weather != null) {
                val condition = when (lang) {
                    AppLanguage.AR -> weather.conditionAr
                    AppLanguage.FR -> weather.conditionFr
                    AppLanguage.EN -> weather.conditionEn
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${weather.tempCelsius}°C • $condition",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = tr(
                                    "المحسوسة ${weather.feelsLikeCelsius}° • آخر تحديث ${weather.updatedAtMorocco}",
                                    "Ressenti ${weather.feelsLikeCelsius}° • MàJ ${weather.updatedAtMorocco}",
                                    "Feels ${weather.feelsLikeCelsius}° • Updated ${weather.updatedAtMorocco}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("${weather.humidityPercent}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Air, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("${weather.windKmh} km/h", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("الصلاة القادمة: $nextPrayerNameAr", "Prochaine : $nextPrayerNameAr", "Next: $nextPrayerNameAr"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tr("المتبقي $remainingText", "Dans $remainingText", "In $remainingText"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    schedule.fullSchedule.forEachIndexed { idx, entry ->
                        val isNext = entry.nameAr == nextPrayerNameAr
                        val title = when (lang) {
                            AppLanguage.AR -> entry.nameAr
                            AppLanguage.FR -> entry.nameFr
                            AppLanguage.EN -> entry.nameEn
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isNext) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = entry.formattedTime,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < schedule.fullSchedule.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

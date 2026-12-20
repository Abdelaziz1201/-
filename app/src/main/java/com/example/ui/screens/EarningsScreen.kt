package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EarningsEntry
import com.example.data.NadorLocations
import com.example.data.TaxiType
import com.example.ui.components.LandmarkDropdownField
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.theme.TaxiNadorThemeExtras
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun EarningsScreen(
    entries: List<EarningsEntry>,
    onAddManualTrip: (pickup: String, dropoff: String, fareDh: Long, taxiType: TaxiType, passengers: Long, note: String) -> Unit,
    onDeleteManualTrip: (String) -> Unit
) {
    val brand = TaxiNadorThemeExtras.brandColors
    var showAddTripSheet by remember { mutableStateOf(false) }

    val startOfTodayMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val todayEarnings = remember(entries, startOfTodayMillis) {
        entries.filter { it.timestampMillis >= startOfTodayMillis }.sumOf { it.fareDh }
    }
    val todayTripsCount = remember(entries, startOfTodayMillis) {
        entries.count { it.timestampMillis >= startOfTodayMillis }
    }
    val totalEarnings = remember(entries) { entries.sumOf { it.fareDh } }
    val avgFare = remember(entries) {
        if (entries.isEmpty()) 0L else totalEarnings / entries.size
    }

    // Build 7-day bars (oldest -> today)
    val dayBuckets = remember(entries) {
        val labels = listOf("أح", "إث", "ثل", "أر", "خم", "جم", "سب")
        val cal = Calendar.getInstance()
        (6 downTo 0).map { daysAgo ->
            val dayStart = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayEnd = dayStart.timeInMillis + 86_400_000L
            val sum = entries.filter { it.timestampMillis in dayStart.timeInMillis until dayEnd }
                .sumOf { it.fareDh }
            cal.timeInMillis = dayStart.timeInMillis
            val label = labels[cal.get(Calendar.DAY_OF_WEEK) - 1]
            label to sum
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "مداخيل اليوم والأسبوع",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "تتبع رحلات التطبيق ورحلات الشارع",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddTripSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.limeVolt,
                        contentColor = brand.onLimeVolt
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("log_manual_trip_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("رحلة شارع", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Hero Today Earnings Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF8C111E), Color(0xFF141418))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "مداخيل اليوم",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFFD1D6)
                            )
                            Text(
                                text = "$todayEarnings د.م.",
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMiniStat("رحلات اليوم", "$todayTripsCount", Modifier.weight(1f))
                        HeroMiniStat("الإجمالي المسجل", "$totalEarnings د.م.", Modifier.weight(1f))
                        HeroMiniStat("متوسط الرحلة", "$avgFare د.م.", Modifier.weight(1f))
                    }
                }
            }
        }

        // Weekly Bar Chart Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("ملخص مداخيل آخر 7 أيام", style = MaterialTheme.typography.titleMedium)
                    }

                    val maxVal = (dayBuckets.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val lime = brand.limeVolt

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        val count = dayBuckets.size
                        val slotW = size.width / count
                        val barW = slotW * 0.46f
                        dayBuckets.forEachIndexed { idx, (_, value) ->
                            val x = idx * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 8f),
                                size = Size(barW, size.height - 16f),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            val frac = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                            val barH = ((size.height - 16f) * frac).coerceAtLeast(if (value > 0) 14f else 0f)
                            if (barH > 0f) {
                                drawRoundRect(
                                    color = if (idx == count - 1) lime else primaryColor,
                                    topLeft = Offset(x, size.height - 8f - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        dayBuckets.forEachIndexed { idx, (label, value) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (idx == dayBuckets.lastIndex) FontWeight.Bold else FontWeight.Normal,
                                    color = if (idx == dayBuckets.lastIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (value > 0) "$value" else "-",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "سجل الرحلات المكتملة (${entries.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (entries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LocalTaxi,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "لم تُسجّل أي رحلة مكتملة بعد",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "اضغط على «رحلة شارع» لتسجيل مدخولك اليومي أو أكمل رحلة من التطبيق.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                EarningsEntryCard(
                    entry = entry,
                    onDelete = if (entry.id.startsWith("manual_")) {
                        { onDeleteManualTrip(entry.id.removePrefix("manual_")) }
                    } else null
                )
            }
        }
    }

    if (showAddTripSheet) {
        AddManualTripSheet(
            onDismiss = { showAddTripSheet = false },
            onSave = { pickup, dropoff, fare, type, passengers, note ->
                onAddManualTrip(pickup, dropoff, fare, type, passengers, note)
                showAddTripSheet = false
            }
        )
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFFFD1D6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun EarningsEntryCard(
    entry: EarningsEntry,
    onDelete: (() -> Unit)?
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("ar-MA")) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${entry.pickup} ← ${entry.dropoff}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaxiTypeBadge(entry.taxiType)
                    Text(
                        text = "${entry.sourceLabel} • ${dateFormat.format(Date(entry.timestampMillis))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "+${entry.fareDh} د.م.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف السجل",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManualTripSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, TaxiType, Long, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brand = TaxiNadorThemeExtras.brandColors

    var pickup by remember { mutableStateOf(NadorLocations.all[0]) }
    var dropoff by remember { mutableStateOf(NadorLocations.all[3]) }
    var taxiType by remember { mutableStateOf(TaxiType.PETIT) }
    val minFare = remember(taxiType) { NadorLocations.minFareDh(taxiType).toLong() }
    var fareDh by remember { mutableLongStateOf(9L) }
    var fareText by remember { mutableStateOf("9") }
    var passengers by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("تسجيل رحلة شارع (نقداً)", style = MaterialTheme.typography.headlineSmall)
            LandmarkDropdownField(label = "نقطة الانطلاق", selected = pickup, onSelect = { pickup = it })
            LandmarkDropdownField(label = "الوجهة", selected = dropoff, onSelect = { dropoff = it })

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TaxiType.entries.forEach { type ->
                    val selected = taxiType == type
                    Surface(
                        onClick = {
                            taxiType = type
                            val typeMin = NadorLocations.minFareDh(type).toLong()
                            if (fareDh < typeMin) {
                                fareDh = typeMin
                                fareText = typeMin.toString()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (type == TaxiType.PETIT) Icons.Rounded.LocalTaxi else Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(type.labelAr, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            val quickChips = if (taxiType == TaxiType.PETIT) {
                listOf(9L, 12L, 15L, 20L, 30L)
            } else {
                listOf(10L, 15L, 20L, 30L, 50L)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { amount ->
                    Surface(
                        onClick = {
                            fareDh = amount
                            fareText = amount.toString()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (fareDh == amount) brand.limeVolt else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$amount",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (fareDh == amount) brand.onLimeVolt else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = fareText,
                onValueChange = { raw ->
                    fareText = raw.filter { it.isDigit() }.take(4)
                    fareText.toLongOrNull()?.let { parsed ->
                        fareDh = parsed.coerceIn(minFare, 2000L)
                    }
                },
                label = {
                    Text(
                        if (taxiType == TaxiType.PETIT) "المبلغ بالدرهم (الحد الأدنى 9 د.م.)"
                        else "المبلغ بالدرهم (د.م.)"
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("ملاحظة (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = {
                    val finalFare = (fareText.toLongOrNull() ?: fareDh).coerceIn(minFare, 2000L)
                    onSave(pickup.shortNameAr, dropoff.shortNameAr, finalFare, taxiType, passengers.toLong(), note)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.limeVolt,
                    contentColor = brand.onLimeVolt
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_manual_trip_button")
            ) {
                val displayFare = (fareText.toLongOrNull() ?: fareDh).coerceIn(minFare, 2000L)
                Text("حفظ في المداخيل ($displayFare د.م.)", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

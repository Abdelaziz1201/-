package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NadorLandmark
import com.example.data.NadorLocations
import com.example.data.RideRequest
import com.example.data.TaxiType
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun TaxiTypeBadge(
    taxiType: TaxiType,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val bg = if (taxiType == TaxiType.PETIT) brand.petitRedContainer else brand.grandTealContainer
    val fg = if (taxiType == TaxiType.PETIT) brand.petitRed else brand.grandTeal
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (taxiType == TaxiType.PETIT) Icons.Rounded.LocalTaxi else Icons.Rounded.DirectionsCar,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = taxiType.labelAr,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun OnlineTogglePill(
    isOnline: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val bg = if (isOnline) brand.limeVolt else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isOnline) brand.onLimeVolt else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = { onToggle(!isOnline) },
        shape = RoundedCornerShape(24.dp),
        color = bg,
        modifier = modifier.testTag("online_status_toggle")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) Color.White else MaterialTheme.colorScheme.outline)
            )
            Text(
                text = if (isOnline) "متصل" else "غير متصل",
                style = MaterialTheme.typography.labelLarge,
                color = fg
            )
        }
    }
}

@Composable
fun RouteTimeline(
    pickup: String,
    dropoff: String,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(22.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.TripOrigin,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(18.dp)
                    .background(colorScheme.outlineVariant)
            )
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = brand.petitRed,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = pickup,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dropoff,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomBidBottomSheet(
    ride: RideRequest,
    initialBidDh: Long,
    onDismiss: () -> Unit,
    onSubmitBid: (bidFareDh: Long, etaMinutes: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brand = TaxiNadorThemeExtras.brandColors
    val rideTaxiType = remember(ride.taxiType) { TaxiType.safeValueOf(ride.taxiType) }
    val minFare = remember(rideTaxiType) { NadorLocations.minFareDh(rideTaxiType).toLong() }
    var bidFare by remember(ride.id, initialBidDh, minFare) {
        mutableLongStateOf(initialBidDh.coerceAtLeast(minFare))
    }
    var etaMinutes by remember(ride.id) { mutableLongStateOf(4L) }

    val quickAmounts = remember(ride.offeredFareDh, minFare) {
        val baseOffer = ride.offeredFareDh.coerceAtLeast(minFare)
        listOf(
            baseOffer,
            baseOffer + 3L,
            baseOffer + 5L,
            baseOffer + 10L
        ).distinct()
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "اقترح ثمنك الخاص",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RouteTimeline(pickup = ride.pickupArea, dropoff = ride.dropoffArea)
                    Text(
                        text = "عرض الراكب الحالي: ${ride.offeredFareDh} د.م. • ${ride.distanceKm} كلم",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Big Stepper for Fare in Moroccan Dirhams
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { bidFare = (bidFare - 1L).coerceAtLeast(minFare) },
                    enabled = bidFare > minFare,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "تخفيض درهم واحد")
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$bidFare د.م.",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (rideTaxiType == TaxiType.PETIT) {
                            "أدنى تعرفة للطاكسي الصغير: $minFare د.م."
                        } else {
                            "السعر المقترح منك"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { if (bidFare < 2000L) bidFare += 1L },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "زيادة درهم واحد")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickAmounts.forEach { amount ->
                    val diff = amount - ride.offeredFareDh
                    val label = if (diff == 0L) "$amount د.م." else "$amount د.م. (+$diff)"
                    FilterChip(
                        selected = bidFare == amount,
                        onClick = { bidFare = amount },
                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = brand.limeVolt,
                            selectedLabelColor = brand.onLimeVolt
                        )
                    )
                }
            }

            // ETA selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("وقت الوصول المتوقع للراكب", style = MaterialTheme.typography.titleSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2L, 4L, 7L, 10L).forEach { mins ->
                        FilterChip(
                            selected = etaMinutes == mins,
                            onClick = { etaMinutes = mins },
                            label = { Text("$mins د") }
                        )
                    }
                }
            }

            Button(
                onClick = { onSubmitBid(bidFare, etaMinutes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_bid_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = brand.limeVolt,
                    contentColor = brand.onLimeVolt
                )
            ) {
                Text(
                    text = "إرسال العرض: $bidFare د.م.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRideBottomSheet(
    onDismiss: () -> Unit,
    onCreateRide: (
        pickup: NadorLandmark,
        dropoff: NadorLandmark,
        taxiType: TaxiType,
        passengers: Long,
        fareDh: Long,
        note: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brand = TaxiNadorThemeExtras.brandColors

    var pickup by remember { mutableStateOf(NadorLocations.all[0]) } // Centre
    var dropoff by remember { mutableStateOf(NadorLocations.all[1]) } // Corniche
    var taxiType by remember { mutableStateOf(TaxiType.PETIT) }
    var passengers by remember { mutableIntStateOf(1) }
    val distanceKm = remember(pickup.key, dropoff.key) {
        NadorLocations.estimateDistanceKm(pickup.key, dropoff.key)
    }
    val minFare = remember(taxiType) { NadorLocations.minFareDh(taxiType).toLong() }
    val suggestedFare = remember(distanceKm, taxiType, passengers) {
        NadorLocations.suggestedFareDh(distanceKm, taxiType, passengers)
    }
    var offeredFare by remember(suggestedFare, minFare) {
        mutableLongStateOf(suggestedFare.toLong().coerceAtLeast(minFare))
    }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "نشر طلب طاكسي جديد",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "حدد نقطة الانطلاق والوجهة في الناظور واقترح السعر الذي يناسبك.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LandmarkDropdownField(
                label = "نقطة الانطلاق",
                selected = pickup,
                onSelect = {
                    pickup = it
                    taxiType = NadorLocations.suggestedTaxiType(it.key, dropoff.key)
                }
            )
            LandmarkDropdownField(
                label = "الوجهة المطلوبة",
                selected = dropoff,
                onSelect = {
                    dropoff = it
                    taxiType = NadorLocations.suggestedTaxiType(pickup.key, it.key)
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TaxiType.entries.forEach { type ->
                    val selected = taxiType == type
                    Surface(
                        onClick = {
                            taxiType = type
                            if (type == TaxiType.PETIT && passengers > 3) passengers = 3
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            if (type == TaxiType.PETIT) brand.petitRedContainer else brand.grandTealContainer
                        } else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) {
                            androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                if (type == TaxiType.PETIT) brand.petitRed else brand.grandTeal
                            )
                        } else null
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (type == TaxiType.PETIT) Icons.Rounded.LocalTaxi else Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = if (selected) {
                                    if (type == TaxiType.PETIT) brand.petitRed else brand.grandTeal
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = type.labelAr,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Passengers stepper & Suggested Price info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("عدد الركاب", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (passengers > 1) passengers-- }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "إنقاص راكب")
                    }
                    Text(
                        text = "$passengers",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    val maxP = if (taxiType == TaxiType.PETIT) 3 else 6
                    IconButton(onClick = { if (passengers < maxP) passengers++ }) {
                        Icon(Icons.Rounded.Add, contentDescription = "إضافة راكب")
                    }
                }
            }

            // Fare Offer Stepper
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (taxiType == TaxiType.PETIT) {
                            "المسافة: $distanceKm كلم • أدنى تعرفة: $minFare د.م."
                        } else {
                            "المسافة التقريبية: $distanceKm كلم • السعر المقترح: $suggestedFare د.م."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { offeredFare = (offeredFare - 1L).coerceAtLeast(minFare) },
                            enabled = offeredFare > minFare
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "تخفيض درهم واحد")
                        }
                        Text(
                            text = "$offeredFare د.م.",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { if (offeredFare < 500L) offeredFare += 1L }) {
                            Icon(Icons.Rounded.Add, contentDescription = "زيادة درهم واحد")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("ملاحظة للسائق (اختياري)") },
                placeholder = { Text("مثال: بجانب المقهى أو معي حقيبة سفر") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 2
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        onCreateRide(pickup, dropoff, taxiType, passengers.toLong(), offeredFare, note)
                    },
                    enabled = pickup.key != dropoff.key,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(52.dp)
                        .testTag("publish_ride_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = brand.limeVolt,
                        contentColor = brand.onLimeVolt
                    )
                ) {
                    Text("نشر الطلب الآن", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun LandmarkDropdownField(
    label: String,
    selected: NadorLandmark,
    onSelect: (NadorLandmark) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .clickable { expanded = true },
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = selected.nameAr,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            NadorLocations.all.forEach { landmark ->
                DropdownMenuItem(
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(landmark.nameAr, style = MaterialTheme.typography.bodyMedium)
                        }
                    },
                    onClick = {
                        onSelect(landmark)
                        expanded = false
                    }
                )
            }
        }
    }
}

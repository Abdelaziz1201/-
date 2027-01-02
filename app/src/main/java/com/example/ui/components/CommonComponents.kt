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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TripOrigin
import kotlinx.coroutines.launch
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
import com.example.data.TaxiShareMode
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
    val bg = if (isOnline) Color(0xFF16A34A) else Color(0xFFDC2626)
    val fg = Color.White
    val label = if (isOnline) {
        com.example.i18n.tr("متصل", "En ligne", "Online")
    } else {
        com.example.i18n.tr("غير متصل", "Hors ligne", "Offline")
    }

    Surface(
        onClick = { onToggle(!isOnline) },
        shape = RoundedCornerShape(24.dp),
        color = bg,
        shadowElevation = 4.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("online_status_toggle")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateRideBottomSheet(
    initialUserLocation: com.example.location.GeoPoint? = null,
    prefillPickup: com.example.data.NadorLandmark? = null,
    prefillDropoff: com.example.data.NadorLandmark? = null,
    prefillTaxiType: TaxiType? = null,
    prefillShareMode: TaxiShareMode = TaxiShareMode.SHARED,
    prefillPassengers: Int = 1,
    onLocationDetected: (com.example.location.GeoPoint) -> Unit = {},
    onDismiss: () -> Unit,
    onCreateRide: (
        pickupArea: String,
        pickupKey: String,
        pickupLat: Double?,
        pickupLng: Double?,
        dropoffArea: String,
        dropoffKey: String,
        dropoffLat: Double?,
        dropoffLng: Double?,
        distanceKm: Double,
        taxiType: TaxiType,
        shareMode: TaxiShareMode,
        passengers: Long,
        fareDh: Long,
        note: String
    ) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brand = TaxiNadorThemeExtras.brandColors

    val defaultPickup = remember(prefillPickup) { prefillPickup ?: NadorLocations.all[0] }
    val defaultDropoff = remember(prefillDropoff) { prefillDropoff ?: NadorLocations.all[1] }

    var pickupText by remember(defaultPickup.key) { mutableStateOf(defaultPickup.nameAr) }
    var pickupKey by remember(defaultPickup.key) { mutableStateOf(defaultPickup.key) }
    var pickupLat by remember(defaultPickup.key) { mutableStateOf<Double?>(defaultPickup.lat) }
    var pickupLng by remember(defaultPickup.key) { mutableStateOf<Double?>(defaultPickup.lng) }
    var pickupStatus by remember(defaultPickup.key) {
        mutableStateOf<String?>(if (prefillPickup != null) "✓ معلم محدد على الخريطة" else null)
    }

    var dropoffText by remember(defaultDropoff.key) { mutableStateOf(defaultDropoff.nameAr) }
    var dropoffKey by remember(defaultDropoff.key) { mutableStateOf(defaultDropoff.key) }
    var dropoffLat by remember(defaultDropoff.key) { mutableStateOf<Double?>(defaultDropoff.lat) }
    var dropoffLng by remember(defaultDropoff.key) { mutableStateOf<Double?>(defaultDropoff.lng) }
    var dropoffStatus by remember(defaultDropoff.key) {
        mutableStateOf<String?>(if (prefillDropoff != null) "✓ معلم محدد على الخريطة" else null)
    }

    var isLocatingGps by remember { mutableStateOf(false) }
    var isGeocodingDropoff by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var pickupMenuExpanded by remember { mutableStateOf(false) }
    var dropoffMenuExpanded by remember { mutableStateOf(false) }

    var taxiType by remember(prefillTaxiType) { mutableStateOf(prefillTaxiType ?: TaxiType.PETIT) }
    var shareMode by remember(prefillShareMode) { mutableStateOf(prefillShareMode) }
    var passengers by remember(prefillPassengers) { mutableIntStateOf(prefillPassengers.coerceIn(1, 6)) }

    val distanceKm = remember(pickupLat, pickupLng, dropoffLat, dropoffLng, pickupKey, dropoffKey) {
        val pLat = pickupLat
        val pLng = pickupLng
        val dLat = dropoffLat
        val dLng = dropoffLng
        if (pLat != null && pLng != null && dLat != null && dLng != null) {
            com.example.location.LocationHelper.distanceKm(pLat, pLng, dLat, dLng)
        } else {
            NadorLocations.estimateDistanceKm(pickupKey, dropoffKey)
        }
    }
    val minFare = remember(taxiType) { NadorLocations.minFareDh(taxiType).toLong() }
    val suggestedFare = remember(distanceKm, taxiType, passengers, shareMode) {
        NadorLocations.suggestedFareDh(distanceKm, taxiType, passengers, shareMode)
    }
    var offeredFare by remember(suggestedFare, minFare) {
        mutableLongStateOf(suggestedFare.toLong().coerceAtLeast(minFare))
    }
    var note by remember { mutableStateOf("") }

    suspend fun applyGpsLocation(point: com.example.location.GeoPoint) {
        pickupLat = point.latitude
        pickupLng = point.longitude
        val nearest = NadorLocations.nearestLandmark(point.latitude, point.longitude)
        pickupKey = nearest.key
        onLocationDetected(point)
        val addr = com.example.location.LocationHelper.reverseGeocode(context, point.latitude, point.longitude)
        pickupText = if (!addr.isNullOrBlank()) addr else "موقعي الحالي (قرب ${nearest.shortNameAr})"
        pickupStatus = "✓ تم تحديد موقعك عبر GPS بدقة"
    }

    fun fetchGpsPickup() {
        scope.launch {
            isLocatingGps = true
            pickupStatus = "جاري تحديد موقعك عبر GPS..."
            val point = com.example.location.LocationHelper.fetchCurrentLocation(context)
            if (point != null) {
                applyGpsLocation(point)
            } else {
                pickupStatus = "تعذر تحديد موقع GPS. تأكد من تفعيل الموقع أو اكتب الحي."
            }
            isLocatingGps = false
        }
    }

    val gpsPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchGpsPickup()
        } else {
            pickupStatus = "لم يُمنح إذن الموقع. يمكنك كتابة العنوان أو اختيار معلم."
        }
    }

    fun triggerGpsPickup() {
        if (com.example.location.LocationHelper.hasLocationPermission(context)) {
            fetchGpsPickup()
        } else {
            gpsPermissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    suspend fun resolveDropoffQuery(query: String, autoSelectTaxiType: Boolean = true): Boolean {
        val clean = query.trim()
        if (clean.isEmpty()) return false
        isGeocodingDropoff = true
        val geocoded = com.example.location.LocationHelper.forwardGeocode(context, clean)
        isGeocodingDropoff = false
        if (geocoded != null) {
            dropoffText = clean.take(80)
            dropoffLat = geocoded.latitude
            dropoffLng = geocoded.longitude
            val nearest = NadorLocations.nearestLandmark(geocoded.latitude, geocoded.longitude)
            dropoffKey = nearest.key
            if (autoSelectTaxiType) {
                taxiType = NadorLocations.suggestedTaxiType(pickupKey, dropoffKey)
            }
            dropoffStatus = "✓ تم تحديد الوجهة على الخريطة (قرب ${nearest.shortNameAr})"
            return true
        }
        val matched = NadorLocations.matchByQuery(clean)
        if (matched != null) {
            dropoffText = matched.nameAr
            dropoffKey = matched.key
            dropoffLat = matched.lat
            dropoffLng = matched.lng
            if (autoSelectTaxiType) {
                taxiType = NadorLocations.suggestedTaxiType(pickupKey, matched.key)
            }
            dropoffStatus = "✓ تمت مطابقة الوجهة مع ${matched.shortNameAr}"
            return true
        }
        dropoffLat = null
        dropoffLng = null
        dropoffKey = "CENTRE"
        dropoffStatus = "سيتم نشر الوجهة كما كتبتها للسائقين"
        return false
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (prefillPickup == null && initialUserLocation != null && pickupText == defaultPickup.nameAr) {
            applyGpsLocation(initialUserLocation)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "نشر طلب طاكسي جديد",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "حدد موقعك عبر GPS واكتب وجهتك بحرية أو اختر معلماً من الناظور.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ── Pickup Section (GPS + Free Text + Dropdown) ───────────────────
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = pickupText,
                        onValueChange = {
                            if (it.length <= 80) {
                                pickupText = it
                                pickupLat = null
                                pickupLng = null
                                pickupStatus = null
                            }
                        },
                        label = { Text("نقطة الانطلاق") },
                        placeholder = { Text("اكتب موقعك أو اضغط GPS") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.TripOrigin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { pickupMenuExpanded = true },
                                modifier = Modifier.testTag("pickup_landmarks_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "اختيار معلم للانطلاق"
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pickup_input")
                    )
                    DropdownMenu(
                        expanded = pickupMenuExpanded,
                        onDismissRequest = { pickupMenuExpanded = false }
                    ) {
                        NadorLocations.all.forEach { landmark ->
                            DropdownMenuItem(
                                text = { Text(landmark.nameAr, style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    pickupText = landmark.nameAr
                                    pickupKey = landmark.key
                                    pickupLat = landmark.lat
                                    pickupLng = landmark.lng
                                    pickupStatus = "✓ معلم محدد على الخريطة"
                                    taxiType = NadorLocations.suggestedTaxiType(landmark.key, dropoffKey)
                                    pickupMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = ::triggerGpsPickup,
                    enabled = !isLocatingGps,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gps_pickup_button")
                ) {
                    if (isLocatingGps) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("جاري تحديد موقعك...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("تحديد موقعي الآن عبر GPS", fontWeight = FontWeight.Bold)
                    }
                }
                pickupStatus?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.startsWith("✓")) brand.emeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── Destination Section (Typed Text + Geocode + Quick Chips) ──────
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = dropoffText,
                        onValueChange = {
                            if (it.length <= 80) {
                                dropoffText = it
                                dropoffLat = null
                                dropoffLng = null
                                dropoffStatus = null
                            }
                        },
                        label = { Text("الوجهة المطلوبة (اكتبها أو اختر)") },
                        placeholder = { Text("مثال: شارع الجيش الملكي، حي المطار، مرجان...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = brand.petitRed
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { scope.launch { resolveDropoffQuery(dropoffText) } },
                                    enabled = !isGeocodingDropoff && dropoffText.isNotBlank(),
                                    modifier = Modifier.testTag("geocode_destination_button")
                                ) {
                                    if (isGeocodingDropoff) {
                                        androidx.compose.material3.CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "تحديد الوجهة على الخريطة"
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { dropoffMenuExpanded = true },
                                    modifier = Modifier.testTag("dropoff_landmarks_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "اختيار معلم للوجهة"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("destination_input")
                    )
                    DropdownMenu(
                        expanded = dropoffMenuExpanded,
                        onDismissRequest = { dropoffMenuExpanded = false }
                    ) {
                        NadorLocations.all.forEach { landmark ->
                            DropdownMenuItem(
                                text = { Text(landmark.nameAr, style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    dropoffText = landmark.nameAr
                                    dropoffKey = landmark.key
                                    dropoffLat = landmark.lat
                                    dropoffLng = landmark.lng
                                    dropoffStatus = "✓ معلم محدد على الخريطة"
                                    taxiType = NadorLocations.suggestedTaxiType(pickupKey, landmark.key)
                                    dropoffMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("CORNICHE", "CENTRE", "GARE_ONCF", "MARJANE", "BENI_ANSAR", "AAROUIT_AIRPORT").forEach { key ->
                        val lm = NadorLocations.find(key) ?: return@forEach
                        val isSelected = dropoffKey == lm.key && dropoffText == lm.nameAr
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                dropoffText = lm.nameAr
                                dropoffKey = lm.key
                                dropoffLat = lm.lat
                                dropoffLng = lm.lng
                                dropoffStatus = "✓ معلم محدد على الخريطة"
                                taxiType = NadorLocations.suggestedTaxiType(pickupKey, lm.key)
                            },
                            label = { Text(lm.shortNameAr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                dropoffStatus?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.startsWith("✓")) brand.emeraldOnline else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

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

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TaxiShareModeSelector(
                        selectedMode = shareMode,
                        onSelectMode = { shareMode = it }
                    )
                    Text(
                        text = if (shareMode == TaxiShareMode.PRIVATE) {
                            com.example.i18n.tr(
                                "حجز الطاكسي كاملاً لك فقط دون مشاركة مع ركاب آخرين",
                                "Course privatisée uniquement pour vous",
                                "Book the entire taxi exclusively for yourself"
                            )
                        } else {
                            com.example.i18n.tr(
                                "مشاركة الرحلة مع ركاب آخرين بتعرفة اقتصادية",
                                "Partage du trajet à tarif économique",
                                "Share the ride at a lower fare"
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        scope.launch {
                            isSubmitting = true
                            val cleanPickup = pickupText.trim()
                            val cleanDropoff = dropoffText.trim()
                            if (dropoffLat == null || dropoffLng == null) {
                                resolveDropoffQuery(cleanDropoff, autoSelectTaxiType = false)
                            }
                            if (pickupLat == null || pickupLng == null) {
                                val matchedP = NadorLocations.matchByQuery(cleanPickup)
                                if (matchedP != null) {
                                    pickupKey = matchedP.key
                                    pickupLat = matchedP.lat
                                    pickupLng = matchedP.lng
                                } else {
                                    val geoP = com.example.location.LocationHelper.forwardGeocode(context, cleanPickup)
                                    if (geoP != null) {
                                        pickupLat = geoP.latitude
                                        pickupLng = geoP.longitude
                                        pickupKey = NadorLocations.nearestLandmark(geoP.latitude, geoP.longitude).key
                                    }
                                }
                            }
                            val pLat = pickupLat
                            val pLng = pickupLng
                            val dLat = dropoffLat
                            val dLng = dropoffLng
                            val finalDist = if (pLat != null && pLng != null && dLat != null && dLng != null) {
                                com.example.location.LocationHelper.distanceKm(pLat, pLng, dLat, dLng)
                            } else {
                                NadorLocations.estimateDistanceKm(pickupKey, dropoffKey)
                            }
                            val safeFinalFare = offeredFare.coerceAtLeast(NadorLocations.minFareDh(taxiType).toLong())
                            isSubmitting = false
                            onCreateRide(
                                cleanPickup,
                                pickupKey,
                                pickupLat,
                                pickupLng,
                                cleanDropoff,
                                dropoffKey,
                                dropoffLat,
                                dropoffLng,
                                finalDist,
                                taxiType,
                                shareMode,
                                passengers.toLong(),
                                safeFinalFare,
                                note
                            )
                        }
                    },
                    enabled = !isSubmitting && pickupText.isNotBlank() && dropoffText.isNotBlank() &&
                        !pickupText.trim().equals(dropoffText.trim(), ignoreCase = true),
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
                    Text(
                        text = if (isSubmitting) "جاري النشر..." else "نشر الطلب الآن",
                        fontWeight = FontWeight.ExtraBold
                    )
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

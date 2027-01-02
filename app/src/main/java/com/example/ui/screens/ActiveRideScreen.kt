package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BidStatus
import com.example.data.ChatMessage
import com.example.data.MoroccanPhoneHelper
import com.example.data.OnlineDriver
import com.example.data.RideBid
import com.example.data.RideContactInfo
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.SosAlert
import com.example.data.TaxiShareMode
import com.example.data.TaxiType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedLabel
import com.example.i18n.tr
import com.example.location.GeoPoint
import com.example.ui.components.EmergencySosDialog
import com.example.ui.components.FocusedRoutePoints
import com.example.ui.components.NadorGoogleMap
import com.example.ui.components.RideChatBottomSheet
import com.example.ui.components.RouteTimeline
import com.example.ui.components.TaxiShareModeBadge
import com.example.ui.components.TaxiTypeBadge
import com.example.ui.theme.TaxiNadorThemeExtras

@Composable
fun ActiveRideScreen(
    profile: UserProfile?,
    driverRidesState: UiState<List<RideRequest>>,
    passengerRidesState: UiState<List<RideRequest>>,
    driverBidsState: UiState<List<RideBid>>,
    isBusy: Boolean,
    onlineDriversState: UiState<List<OnlineDriver>> = UiState.Success(emptyList()),
    currentUserId: String = "",
    chatMessages: List<ChatMessage> = emptyList(),
    isSendingMessage: Boolean = false,
    activeRideContact: RideContactInfo? = null,
    driverRatingStats: Map<String, Pair<Double, Int>> = emptyMap(),
    ratedRideIds: Set<String> = emptySet(),
    onRequestRateRide: (RideRequest) -> Unit = {},
    onSendChatMessage: (RideRequest, String) -> Unit = { _, _ -> },
    userLocation: GeoPoint? = null,
    sosAlerts: List<SosAlert> = emptyList(),
    myActiveSosAlert: SosAlert? = null,
    focusedSosAlertId: String? = null,
    onTriggerSos: (rideId: String, area: String, note: String) -> Unit = { _, _, _ -> },
    onResolveSos: () -> Unit = {},
    onLocationDetected: (GeoPoint) -> Unit = {},
    onLocationMessage: (String) -> Unit = {},
    onUpdateRideStatus: (String, RideStatus, String) -> Unit,
    onWithdrawBid: (RideBid) -> Unit,
    onGoToRadar: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val role = UserRole.safeValueOf(profile?.role)
    val brand = TaxiNadorThemeExtras.brandColors
    var showChatSheet by remember { mutableStateOf(false) }
    var showSosDialog by remember { mutableStateOf(false) }
    var pendingCancelRideId by remember { mutableStateOf<String?>(null) }

    val activeRide = if (role == UserRole.DRIVER) {
        (driverRidesState as? UiState.Success)?.data
            ?.firstOrNull { RideStatus.safeValueOf(it.status).isActive }
    } else {
        (passengerRidesState as? UiState.Success)?.data
            ?.firstOrNull { RideStatus.safeValueOf(it.status).isActive }
    }

    val pendingBids = (driverBidsState as? UiState.Success)?.data.orEmpty()
        .filter { BidStatus.safeValueOf(it.status) == BidStatus.PENDING }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = if (role == UserRole.DRIVER) "رحلتي النشطة وعروضي" else "تتبع رحلتك",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (activeRide != null) "تابع حالة الرحلة خطوة بخطوة"
                    else "لا توجد رحلة قيد التنفيذ حالياً",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activeRide == null) {
            val unratedCompleted = if (role == UserRole.PASSENGER) {
                (passengerRidesState as? UiState.Success)?.data.orEmpty()
                    .firstOrNull {
                        RideStatus.safeValueOf(it.status) == RideStatus.COMPLETED &&
                            it.assignedDriverId.isNotBlank() &&
                            !ratedRideIds.contains(it.id)
                    }
            } else null

            if (unratedCompleted != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tr("قيّم رحلتك الأخيرة", "Évaluez votre dernière course", "Rate your last ride"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${unratedCompleted.assignedDriverName.ifBlank { "طاكسي" }} • ${unratedCompleted.pickupArea} → ${unratedCompleted.dropoffArea}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onRequestRateRide(unratedCompleted) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("rate_last_ride_button")
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("إضافة تقييم الآن", "Noter maintenant", "Rate now"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                EmptyRidesCard(
                    title = "لا توجد رحلة نشطة",
                    subtitle = if (role == UserRole.DRIVER) {
                        "تصفح رادار طلبات الناظور واقبل رحلة أو أرسل عرضك للانطلاق."
                    } else {
                        "انشر طلب رحلة من شاشة الطلبات وانتظر قبول أحد السائقين."
                    },
                    actionLabel = "الانتقال إلى الطلبات",
                    onAction = onGoToRadar
                )
            }
        } else {
            val status = RideStatus.safeValueOf(activeRide.status)
            val agreedFare = if (activeRide.agreedFareDh > 0L) activeRide.agreedFareDh else activeRide.offeredFareDh

            item {
                val trackedDriver = if (role == UserRole.PASSENGER && activeRide.assignedDriverId.isNotBlank()) {
                    (onlineDriversState as? UiState.Success)?.data
                        ?.firstOrNull { it.driverId == activeRide.assignedDriverId }
                } else null
                val trackedDriverPoint = if (role == UserRole.PASSENGER) {
                    when {
                        activeRide.driverLat != null && activeRide.driverLng != null ->
                            GeoPoint(activeRide.driverLat, activeRide.driverLng)
                        trackedDriver?.lat != null && trackedDriver.lng != null ->
                            GeoPoint(trackedDriver.lat, trackedDriver.lng)
                        else -> null
                    }
                } else null
                val trackedDriverLabel = activeRide.assignedTaxiNumber.ifBlank {
                    trackedDriver?.taxiNumber.orEmpty()
                }.ifBlank {
                    activeRide.assignedDriverName.ifBlank { "طاكسي" }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NadorGoogleMap(
                        rides = emptyList(),
                        selectedRideId = null,
                        onRidePinClick = {},
                        focusedRoute = FocusedRoutePoints(
                            pickupKey = activeRide.pickupKey,
                            dropoffKey = activeRide.dropoffKey,
                            pickupLabel = activeRide.pickupArea,
                            dropoffLabel = activeRide.dropoffArea,
                            pickupLat = activeRide.pickupLat,
                            pickupLng = activeRide.pickupLng,
                            dropoffLat = activeRide.dropoffLat,
                            dropoffLng = activeRide.dropoffLng
                        ),
                        activeRideStatus = status,
                        userLocation = userLocation,
                        trackedDriverLocation = trackedDriverPoint,
                        trackedDriverLabel = trackedDriverLabel,
                        sosAlerts = if (role == UserRole.DRIVER) sosAlerts else emptyList(),
                        focusedSosAlertId = focusedSosAlertId,
                        onLocationDetected = onLocationDetected,
                        onLocationError = onLocationMessage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                    )

                    // Real-time tracking indicator strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (role == UserRole.DRIVER || trackedDriverPoint != null) {
                            brand.emeraldOnline.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (role == UserRole.DRIVER || trackedDriverPoint != null) {
                                            brand.emeraldOnline
                                        } else {
                                            brand.amberWarm
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    role == UserRole.DRIVER -> "موقعك يُرسل مباشرة للراكب في الوقت الفعلي"
                                    trackedDriverPoint != null -> "تتبع الطاكسي مباشر على الخريطة الحقيقية"
                                    else -> "في انتظار إشارة GPS المباشرة من السائق..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = status.labelAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = "$agreedFare د.م.",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        // Step progress pills
                        RideStepIndicator(currentStatus = status)

                        RouteTimeline(
                            pickup = activeRide.pickupArea,
                            dropoff = activeRide.dropoffArea
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (role == UserRole.DRIVER) Icons.Rounded.Person else Icons.Rounded.LocalTaxi,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (role == UserRole.DRIVER) activeRide.passengerName
                                        else activeRide.assignedDriverName.ifBlank { "سائق طاكسي" },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (role == UserRole.DRIVER) "دفع نقداً • ${activeRide.distanceKm} كلم"
                                        else buildString {
                                            append("رقم الطاكسي: ")
                                            append(activeRide.assignedTaxiNumber.ifBlank { "—" })
                                            driverRatingStats[activeRide.assignedDriverId]?.let { (avg, cnt) ->
                                                append(" • ★ ${"%.1f".format(avg)} ($cnt)")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TaxiShareModeBadge(TaxiShareMode.safeValueOf(activeRide.shareMode))
                                TaxiTypeBadge(TaxiType.safeValueOf(activeRide.taxiType))
                            }
                        }

                        if (activeRide.note.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "ملاحظة: ${activeRide.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Live In-Ride Chat Button (Passenger <-> Driver)
                        Button(
                            onClick = { showChatSheet = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_live_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (role == UserRole.DRIVER) "محادثة مباشرة مع الراكب" else "محادثة مباشرة مع السائق",
                                fontWeight = FontWeight.Bold
                            )
                            if (chatMessages.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ) {
                                    Text("${chatMessages.size}")
                                }
                            }
                        }

                        // Confirmed customer phone (strictly visible ONLY after ride acceptance while active) + Driver Emergency SOS
                        if (role == UserRole.DRIVER) {
                            val passengerPhone = if (status.isActive) {
                                activeRideContact?.passengerPhone.orEmpty()
                            } else {
                                ""
                            }
                            if (passengerPhone.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = brand.emeraldOnline.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("accepted_passenger_phone_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Phone,
                                            contentDescription = null,
                                            tint = brand.emeraldOnline,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr(
                                                    "رقم هاتف الراكب (بعد قبول الرحلة)",
                                                    "Téléphone du passager (course acceptée)",
                                                    "Passenger phone (ride accepted)"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = passengerPhone,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = brand.emeraldOnline
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (passengerPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(
                                                Intent.ACTION_DIAL,
                                                Uri.parse(MoroccanPhoneHelper.toDialUri(passengerPhone))
                                            )
                                            runCatching { context.startActivity(intent) }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("call_passenger_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Phone,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            tr("اتصال بالزبون", "Appeler client", "Call rider"),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Button(
                                    onClick = { showSosDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("driver_sos_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (myActiveSosAlert != null) {
                                            tr("SOS نشط (إيقاف)", "SOS actif (stop)", "SOS active (stop)")
                                        } else {
                                            tr("طوارئ SOS", "Urgence SOS", "SOS")
                                        },
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        if (role == UserRole.DRIVER) {
                            val nextAction = when (status) {
                                RideStatus.ACCEPTED -> RideStatus.EN_ROUTE to "أنا في الطريق للراكب"
                                RideStatus.EN_ROUTE -> RideStatus.ARRIVED to "وصلت لنقطة الانطلاق"
                                RideStatus.ARRIVED -> RideStatus.IN_PROGRESS to "بدء الرحلة الآن"
                                RideStatus.IN_PROGRESS -> RideStatus.COMPLETED to "إتمام الرحلة وتحصيل $agreedFare د.م."
                                else -> null
                            }

                            nextAction?.let { (nextStatus, label) ->
                                Button(
                                    onClick = { onUpdateRideStatus(activeRide.id, nextStatus, "") },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (nextStatus == RideStatus.COMPLETED) MaterialTheme.colorScheme.primary else brand.limeVolt,
                                        contentColor = if (nextStatus == RideStatus.COMPLETED) Color.White else brand.onLimeVolt
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("ride_next_status_button")
                                ) {
                                    Icon(
                                        imageVector = when (nextStatus) {
                                            RideStatus.EN_ROUTE -> Icons.Rounded.Navigation
                                            RideStatus.ARRIVED -> Icons.Rounded.DirectionsCar
                                            RideStatus.IN_PROGRESS -> Icons.Rounded.Flag
                                            else -> Icons.Rounded.CheckCircle
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(label, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            if (status != RideStatus.IN_PROGRESS) {
                                OutlinedButton(
                                    onClick = { pendingCancelRideId = activeRide.id },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("driver_cancel_ride_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إلغاء الرحلة")
                                }
                            }
                        } else if (status != RideStatus.IN_PROGRESS) {
                            OutlinedButton(
                                onClick = { pendingCancelRideId = activeRide.id },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("passenger_cancel_ride_button")
                            ) {
                                Text("إلغاء الطلب")
                            }
                        }
                    }
                }
            }
        }

        // Driver Pending Bids Section
        if (role == UserRole.DRIVER && pendingBids.isNotEmpty()) {
            item {
                Text(
                    text = "عروضك المرسلة بانتظار رد الركاب (${pendingBids.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(pendingBids, key = { it.id }) { bid ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "عرض بقيمة ${bid.bidFareDh} د.م.",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "وصول خلال ${bid.etaMinutes} د • ${BidStatus.safeValueOf(bid.status).labelAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onWithdrawBid(bid) }) {
                            Text("سحب العرض", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showChatSheet && activeRide != null) {
        RideChatBottomSheet(
            peerName = if (role == UserRole.DRIVER) activeRide.passengerName
            else activeRide.assignedDriverName.ifBlank { "سائق طاكسي" },
            peerSubtitle = if (role == UserRole.DRIVER) {
                "الراكب • ${activeRide.pickupArea}"
            } else {
                "طاكسي رقم ${activeRide.assignedTaxiNumber.ifBlank { "—" }} • محادثة فورية"
            },
            currentUserId = currentUserId,
            currentRole = role,
            messages = chatMessages,
            isSending = isSendingMessage,
            onSendMessage = { text -> onSendChatMessage(activeRide, text) },
            onDismiss = { showChatSheet = false }
        )
    }

    if (showSosDialog && activeRide != null) {
        val taxiTypeLabel = TaxiType.safeValueOf(profile?.taxiType).localizedLabel(lang)
        EmergencySosDialog(
            driverName = profile?.displayName.orEmpty().ifBlank { "سائق" },
            taxiNumber = profile?.taxiNumber.orEmpty(),
            taxiTypeLabel = taxiTypeLabel,
            pickupArea = activeRide.pickupArea,
            dropoffArea = activeRide.dropoffArea,
            currentLocation = userLocation,
            isMySosActive = myActiveSosAlert != null,
            isBusy = isBusy,
            onTriggerSos = { note ->
                onTriggerSos(activeRide.id, activeRide.pickupArea, note)
            },
            onResolveSos = onResolveSos,
            onDismiss = { showSosDialog = false }
        )
    }

    pendingCancelRideId?.let { rideIdToCancel ->
        com.example.ui.components.CancelRideReasonDialog(
            role = role,
            isBusy = isBusy,
            onDismiss = { pendingCancelRideId = null },
            onConfirmCancel = { reason ->
                onUpdateRideStatus(rideIdToCancel, RideStatus.CANCELLED, reason)
                pendingCancelRideId = null
            }
        )
    }
}

@Composable
private fun RideStepIndicator(currentStatus: RideStatus) {
    val steps = listOf(
        RideStatus.ACCEPTED to "قبول",
        RideStatus.EN_ROUTE to "في الطريق",
        RideStatus.ARRIVED to "وصول",
        RideStatus.IN_PROGRESS to "الرحلة"
    )
    val currentIndex = steps.indexOfFirst { it.first == currentStatus }.coerceAtLeast(0)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEachIndexed { idx, (_, label) ->
            val reached = idx <= currentIndex
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (reached) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reached) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

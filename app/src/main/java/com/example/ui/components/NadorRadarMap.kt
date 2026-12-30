package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RideRequest
import com.example.data.TaxiType
import com.example.location.GeoPoint
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlin.math.roundToInt

@Composable
fun NadorRadarMap(
    rides: List<RideRequest>,
    selectedRideId: String?,
    onRidePinClick: (RideRequest) -> Unit,
    modifier: Modifier = Modifier,
    onlineDrivers: List<OnlineDriver> = emptyList(),
    showDriversMode: Boolean = false,
    focusedRoute: Pair<String, String>? = null,
    showWatermarkLabels: Boolean = true,
    userLocation: GeoPoint? = null,
    trackedDriverLocation: GeoPoint? = null,
    trackedDriverLabel: String? = null,
    isGpsTracking: Boolean = false,
    gpsStatusLabel: String? = null,
    onGpsChipClick: (() -> Unit)? = null
) {
    val brand = TaxiNadorThemeExtras.brandColors
    val colorScheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "radarPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val selectedRide = focusedRoute?.let { null }
        ?: rides.firstOrNull { it.id == selectedRideId }
        ?: rides.firstOrNull()

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        color = brand.mapLand,
        tonalElevation = 2.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Green parks / Bouarg agricultural plain
                val parkPath = Path().apply {
                    moveTo(w * 0.56f, h * 0.72f)
                    quadraticTo(w * 0.72f, h * 0.65f, w * 0.85f, h * 0.84f)
                    lineTo(w * 0.98f, h * 0.98f)
                    lineTo(w * 0.52f, h * 0.98f)
                    close()
                }
                drawPath(parkPath, color = brand.mapPark)

                // Stylized Gourougou mountain ridge on west
                val westHill = Path().apply {
                    moveTo(0f, h * 0.14f)
                    quadraticTo(w * 0.18f, h * 0.24f, w * 0.14f, h * 0.50f)
                    quadraticTo(w * 0.08f, h * 0.64f, 0f, h * 0.62f)
                    close()
                }
                drawPath(westHill, color = brand.mapPark.copy(alpha = 0.75f))

                // Iconic Marchica Lagoon (بحيرة مارتشيكا) on the NE / East side
                val lagoonPath = Path().apply {
                    moveTo(w * 0.52f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.76f)
                    quadraticTo(w * 0.88f, h * 0.72f, w * 0.77f, h * 0.64f)
                    quadraticTo(w * 0.63f, h * 0.55f, w * 0.60f, h * 0.43f)
                    quadraticTo(w * 0.57f, h * 0.30f, w * 0.54f, h * 0.18f)
                    quadraticTo(w * 0.50f, h * 0.08f, w * 0.52f, 0f)
                    close()
                }
                drawPath(lagoonPath, color = brand.mapWater)

                val deepLagoonPath = Path().apply {
                    moveTo(w * 0.68f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * 0.62f)
                    quadraticTo(w * 0.84f, h * 0.54f, w * 0.74f, h * 0.38f)
                    quadraticTo(w * 0.66f, h * 0.22f, w * 0.68f, 0f)
                    close()
                }
                drawPath(deepLagoonPath, color = brand.mapWaterDeep.copy(alpha = 0.7f))

                // Secondary city grid streets
                val streetStroke = Stroke(width = 3f, cap = StrokeCap.Round)
                drawLine(brand.mapRoad, Offset(w * 0.22f, h * 0.36f), Offset(w * 0.58f, h * 0.36f), strokeWidth = 3f)
                drawLine(brand.mapRoad, Offset(w * 0.24f, h * 0.48f), Offset(w * 0.59f, h * 0.48f), strokeWidth = 3f)
                drawLine(brand.mapRoad, Offset(w * 0.30f, h * 0.59f), Offset(w * 0.66f, h * 0.59f), strokeWidth = 3f)
                drawLine(brand.mapRoad, Offset(w * 0.38f, h * 0.24f), Offset(w * 0.38f, h * 0.72f), strokeWidth = 3f)
                drawLine(brand.mapRoad, Offset(w * 0.50f, h * 0.25f), Offset(w * 0.50f, h * 0.75f), strokeWidth = 3f)

                // Major Nador corridors (Av. Hassan II / Beni Ansar / Selouane / Zeghanghane / Corniche)
                val majorStroke = Stroke(width = 7f, cap = StrokeCap.Round)
                // Beni Ansar -> Centre -> Selouane -> Aaroui
                val northSouth = Path().apply {
                    moveTo(w * 0.46f, 0f)
                    quadraticTo(w * 0.45f, h * 0.28f, w * 0.44f, h * 0.46f)
                    quadraticTo(w * 0.44f, h * 0.68f, w * 0.41f, h * 0.80f)
                    quadraticTo(w * 0.35f, h * 0.88f, w * 0.26f, h)
                }
                drawPath(northSouth, color = brand.mapMajorRoad, style = majorStroke)

                // Zeghanghane -> Centre -> Corniche
                val westEast = Path().apply {
                    moveTo(0f, h * 0.46f)
                    quadraticTo(w * 0.28f, h * 0.44f, w * 0.44f, h * 0.46f)
                    lineTo(w * 0.57f, h * 0.42f)
                }
                drawPath(westEast, color = brand.mapMajorRoad, style = majorStroke)

                // Corniche scenic boulevard hugging Marchica
                val corniche = Path().apply {
                    moveTo(w * 0.51f, h * 0.08f)
                    quadraticTo(w * 0.55f, h * 0.28f, w * 0.58f, h * 0.43f)
                    quadraticTo(w * 0.62f, h * 0.58f, w * 0.74f, h * 0.68f)
                    lineTo(w * 0.86f, h * 0.88f)
                }
                drawPath(corniche, color = brand.mapRoad, style = Stroke(width = 6f, cap = StrokeCap.Round))

                // Subtle Nador center radar pulse
                val centerPt = Offset(w * 0.44f, h * 0.46f)
                drawCircle(
                    color = colorScheme.primary.copy(alpha = (1f - pulse) * 0.22f),
                    radius = (18f + pulse * 64f),
                    center = centerPt
                )
                drawCircle(
                    color = colorScheme.primary.copy(alpha = 0.28f),
                    radius = 8f,
                    center = centerPt
                )

                // Draw active route arc (either focusedRoute or selectedRide)
                val pair = focusedRoute ?: selectedRide?.let { it.pickupKey to it.dropoffKey }
                if (pair != null) {
                    val startLandmark = NadorLocations.find(pair.first)
                    val endLandmark = NadorLocations.find(pair.second)
                    if (startLandmark != null && endLandmark != null) {
                        val p1 = Offset(w * startLandmark.mapX, h * startLandmark.mapY)
                        val p2 = Offset(w * endLandmark.mapX, h * endLandmark.mapY)
                        val mid = Offset((p1.x + p2.x) / 2f - 18f, (p1.y + p2.y) / 2f - 22f)
                        val routePath = Path().apply {
                            moveTo(p1.x, p1.y)
                            quadraticTo(mid.x, mid.y, p2.x, p2.y)
                        }
                        drawPath(
                            path = routePath,
                            color = colorScheme.primary.copy(alpha = 0.25f),
                            style = Stroke(width = 14f, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = routePath,
                            color = colorScheme.primary,
                            style = Stroke(
                                width = 5f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), -pulse * 42f)
                            )
                        )
                        // Start & Destination nodes
                        drawCircle(color = brand.limeVolt, radius = 11f, center = p1)
                        drawCircle(color = Color(0xFF0D0D0F), radius = 5f, center = p1)
                        drawCircle(color = brand.petitRed, radius = 11f, center = p2)
                        drawCircle(color = Color.White, radius = 4.5f, center = p2)
                    }
                }
                // Live User GPS pulsing blue halo on canvas
                if (userLocation != null) {
                    val (ux, uy) = NadorLocations.projectToMap(userLocation.latitude, userLocation.longitude)
                    val userCenter = Offset(w * ux, h * uy)
                    drawCircle(
                        color = Color(0xFF2196F3).copy(alpha = (1f - pulse) * 0.34f),
                        radius = 14f + pulse * 44f,
                        center = userCenter
                    )
                    drawCircle(
                        color = Color(0xFF2196F3).copy(alpha = 0.22f),
                        radius = 20f,
                        center = userCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 10f,
                        center = userCenter
                    )
                    drawCircle(
                        color = Color(0xFF2196F3),
                        radius = 7f,
                        center = userCenter
                    )
                }

                // Keep unused variable quiet
                streetStroke.width
            }

            // Static subtle landmark labels (Nador geography)
            if (showWatermarkLabels) {
                MapLabel("بحيرة مارتشيكا", 0.78f, 0.20f, widthPx, heightPx, isWater = true)
                MapLabel("بني أنصار", 0.44f, 0.08f, widthPx, heightPx)
                MapLabel("وسط المدينة", 0.44f, 0.46f, widthPx, heightPx)
                MapLabel("أزغنغان", 0.14f, 0.42f, widthPx, heightPx)
                MapLabel("سلوان", 0.41f, 0.80f, widthPx, heightPx)
                MapLabel("بوعرك", 0.71f, 0.74f, widthPx, heightPx)
            }

            // Live Open Ride Pickup Pins (Driver Radar mode)
            if (focusedRoute == null && !showDriversMode) {
                rides.take(8).forEachIndexed { idx, ride ->
                    val lm = NadorLocations.find(ride.pickupKey) ?: return@forEachIndexed
                    val isSelected = ride.id == selectedRide?.id
                    val taxiType = TaxiType.safeValueOf(ride.taxiType)
                    val jitterX = ((idx % 3) - 1) * 10
                    val jitterY = ((idx / 3) - 1) * 8
                    val pinColor = if (taxiType == TaxiType.PETIT) brand.petitRed else brand.grandTeal
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (lm.mapX * widthPx).roundToInt() - 46 + jitterX,
                                    y = (lm.mapY * heightPx).roundToInt() - 46 + jitterY
                                )
                            }
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onRidePinClick(ride) }
                            .semantics {
                                contentDescription = "طلب من ${ride.pickupArea} بـ ${ride.offeredFareDh} درهم"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) brand.limeVolt else pinColor)
                                .border(
                                    width = if (isSelected) 2.dp else 1.5.dp,
                                    color = if (isSelected) Color(0xFF0D0D0F) else Color.White,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${ride.offeredFareDh} د",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                ),
                                color = if (isSelected) brand.onLimeVolt else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Live Online Driver Taxi Pins (Passenger Radar mode)
            if (showDriversMode) {
                onlineDrivers.take(10).forEachIndexed { idx, driver ->
                    val (mapX, mapY) = if (driver.lat != null && driver.lng != null) {
                        NadorLocations.projectToMap(driver.lat, driver.lng)
                    } else {
                        val lm = NadorLocations.find(driver.zoneKey) ?: NadorLocations.find("CENTRE") ?: return@forEachIndexed
                        lm.mapX to lm.mapY
                    }
                    val taxiType = TaxiType.safeValueOf(driver.taxiType)
                    val hasRealGps = driver.lat != null && driver.lng != null
                    val jitterX = if (hasRealGps) 0 else ((idx % 3) - 1) * 18
                    val jitterY = if (hasRealGps) 0 else ((idx / 3) - 1) * 14
                    val pinColor = if (taxiType == TaxiType.PETIT) brand.petitRed else brand.grandTeal
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (mapX * widthPx).roundToInt() - 28 + jitterX,
                                    y = (mapY * heightPx).roundToInt() - 28 + jitterY
                                )
                            }
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(pinColor)
                            .border(2.dp, brand.emeraldOnline, CircleShape)
                            .semantics {
                                contentDescription = "سائق متصل ${driver.displayName} في ${driver.preferredZone}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalTaxi,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Corner Legend pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surface.copy(alpha = 0.88f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = when {
                        focusedRoute != null -> "مسار الرحلة • الناظور"
                        showDriversMode -> "سائقون متصلون الآن (${onlineDrivers.size})"
                        else -> "رادار طلبات الناظور (${rides.size})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            }

            // Live GPS Status Pill (Top-End)
            if (gpsStatusLabel != null) {
                val gpsColor = when {
                    isGpsTracking && userLocation != null -> brand.emeraldOnline
                    isGpsTracking -> colorScheme.primary
                    else -> colorScheme.error
                }
                val gpsIcon = when {
                    isGpsTracking && userLocation != null -> Icons.Rounded.GpsFixed
                    isGpsTracking -> Icons.Rounded.GpsNotFixed
                    else -> Icons.Rounded.GpsOff
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surface.copy(alpha = 0.92f),
                    onClick = { onGpsChipClick?.invoke() },
                    enabled = onGpsChipClick != null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = gpsIcon,
                            contentDescription = gpsStatusLabel,
                            tint = gpsColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = gpsStatusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }

            // Tracked live driver marker during active ride (or pickup fallback)
            if (trackedDriverLocation != null) {
                val (dx, dy) = NadorLocations.projectToMap(
                    trackedDriverLocation.latitude,
                    trackedDriverLocation.longitude
                )
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (dx * widthPx).roundToInt() - 32,
                                y = (dy * heightPx).roundToInt() - 32
                            )
                        }
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary)
                        .border(2.5.dp, Color.White, CircleShape)
                        .semantics {
                            contentDescription = trackedDriverLabel ?: "موقع السائق المباشر"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalTaxi,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (focusedRoute != null) {
                val start = NadorLocations.find(focusedRoute.first)
                if (start != null) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (start.mapX * widthPx).roundToInt() - 28,
                                    y = (start.mapY * heightPx).roundToInt() - 56
                                )
                            }
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary)
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalTaxi,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLabel(
    text: String,
    xFraction: Float,
    yFraction: Float,
    widthPx: Float,
    heightPx: Float,
    isWater: Boolean = false
) {
    val color = if (isWater) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    }
    Box(
        modifier = Modifier.offset {
            IntOffset(
                x = ((xFraction * widthPx) - 48f).roundToInt().coerceAtLeast(8),
                y = ((yFraction * heightPx) - 14f).roundToInt().coerceAtLeast(8)
            )
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isWater) FontWeight.Bold else FontWeight.Medium
            ),
            color = color
        )
    }
}

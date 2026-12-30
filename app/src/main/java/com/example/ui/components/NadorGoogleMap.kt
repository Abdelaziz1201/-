package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import com.example.BuildConfig
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RideRequest
import com.example.data.TaxiType
import com.example.location.GeoPoint
import com.example.location.LocationHelper
import com.example.ui.theme.TaxiNadorThemeExtras
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.launch

data class FocusedRoutePoints(
    val pickupKey: String,
    val dropoffKey: String,
    val pickupLabel: String,
    val dropoffLabel: String,
    val pickupLat: Double? = null,
    val pickupLng: Double? = null,
    val dropoffLat: Double? = null,
    val dropoffLng: Double? = null
) {
    fun resolvePickupLatLng(): LatLng {
        if (pickupLat != null && pickupLng != null) return LatLng(pickupLat, pickupLng)
        val lm = NadorLocations.find(pickupKey) ?: NadorLocations.all.first()
        return LatLng(lm.lat, lm.lng)
    }

    fun resolveDropoffLatLng(): LatLng {
        if (dropoffLat != null && dropoffLng != null) return LatLng(dropoffLat, dropoffLng)
        val lm = NadorLocations.find(dropoffKey) ?: NadorLocations.all[1]
        return LatLng(lm.lat, lm.lng)
    }
}

private const val DARK_MAP_STYLE_JSON = """
[
  {"elementType":"geometry","stylers":[{"color":"#1c1f24"}]},
  {"elementType":"labels.text.fill","stylers":[{"color":"#a6b0bc"}]},
  {"elementType":"labels.text.stroke","stylers":[{"color":"#14171c"}]},
  {"featureType":"administrative","elementType":"geometry.stroke","stylers":[{"color":"#333a44"}]},
  {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#1b2e26"}]},
  {"featureType":"road","elementType":"geometry","stylers":[{"color":"#2c313a"}]},
  {"featureType":"road.arterial","elementType":"geometry","stylers":[{"color":"#373e49"}]},
  {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#493436"}]},
  {"featureType":"water","elementType":"geometry","stylers":[{"color":"#102a42"}]}
]
"""

private fun isValidMapsKey(raw: String?): Boolean {
    val key = raw?.trim().orEmpty()
    return key.length >= 15 &&
        key != "MY_MAPS_API_KEY" &&
        !key.startsWith("MY_") &&
        !key.contains(" ") &&
        !key.contains("\n")
}

fun isGoogleMapsApiKeyConfigured(context: Context? = null): Boolean {
    if (!isValidMapsKey(BuildConfig.MAPS_API_KEY)) return false
    if (context == null) return true
    return try {
        @Suppress("DEPRECATION")
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            PackageManager.GET_META_DATA
        )
        val manifestKey = appInfo.metaData?.getString("com.google.android.geo.API_KEY")
        isValidMapsKey(manifestKey)
    } catch (_: Exception) {
        false
    }
}

private fun isGooglePlayServicesReady(context: Context): Boolean = try {
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
} catch (_: Exception) {
    false
}

private fun safeDefaultMarker(hue: Float): BitmapDescriptor? =
    runCatching { BitmapDescriptorFactory.defaultMarker(hue) }.getOrNull()

@Composable
fun NadorGoogleMap(
    rides: List<RideRequest>,
    selectedRideId: String?,
    onRidePinClick: (RideRequest) -> Unit,
    modifier: Modifier = Modifier,
    onlineDrivers: List<OnlineDriver> = emptyList(),
    showDriversMode: Boolean = false,
    focusedRoute: FocusedRoutePoints? = null,
    userLocation: GeoPoint? = null,
    trackedDriverLocation: GeoPoint? = null,
    trackedDriverLabel: String? = null,
    onLocationDetected: (GeoPoint) -> Unit = {},
    onLocationError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brand = TaxiNadorThemeExtras.brandColors
    val colorScheme = MaterialTheme.colorScheme
    val mapsReady = remember(context) {
        isGoogleMapsApiKeyConfigured(context) && isGooglePlayServicesReady(context)
    }

    var mapsInitialized by remember { mutableStateOf(false) }
    var mapInitFailed by remember { mutableStateOf(false) }
    var mapLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(mapsReady) {
        if (!mapsReady) return@LaunchedEffect
        try {
            val initStatus = MapsInitializer.initialize(
                context.applicationContext,
                MapsInitializer.Renderer.LATEST
            ) {
                mapsInitialized = true
            }
            if (initStatus != ConnectionResult.SUCCESS) {
                mapInitFailed = true
            }
        } catch (t: Throwable) {
            Log.e("NadorGoogleMap", "Failed to initialize Google Maps SDK", t)
            mapInitFailed = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }
    var isGpsEnabled by remember {
        mutableStateOf(LocationHelper.isLocationServiceEnabled(context))
    }
    var hasAutoCenteredOnUser by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }

    // Refresh permission and GPS toggle state whenever user returns from Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = LocationHelper.hasLocationPermission(context)
                isGpsEnabled = LocationHelper.isLocationServiceEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val nadorCenter = remember {
        LatLng(LocationHelper.NADOR_CENTER.latitude, LocationHelper.NADOR_CENTER.longitude)
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(nadorCenter, 13.0f)
    }

    // Continuous foreground live GPS tracking while this map screen is visible
    LaunchedEffect(hasLocationPermission, isGpsEnabled, context) {
        if (!hasLocationPermission || !isGpsEnabled) return@LaunchedEffect
        LocationHelper.observeLocationUpdates(context).collect { point ->
            onLocationDetected(point)
            if (
                !hasAutoCenteredOnUser &&
                focusedRoute == null &&
                mapsReady &&
                mapsInitialized &&
                !mapInitFailed &&
                mapLoaded
            ) {
                hasAutoCenteredOnUser = true
                runCatching {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(point.latitude, point.longitude),
                            14.8f
                        )
                    )
                }
            }
        }
    }

    suspend fun locateAndCenter() {
        isLocating = true
        isGpsEnabled = LocationHelper.isLocationServiceEnabled(context)
        if (!isGpsEnabled) {
            isLocating = false
            onLocationError("خدمة الموقع (GPS) غير مفعّلة في الهاتف. يرجى تشغيلها.")
            runCatching {
                val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            return
        }
        val point = LocationHelper.fetchCurrentLocation(context)
        isLocating = false
        if (point != null) {
            onLocationDetected(point)
            hasAutoCenteredOnUser = true
            if (mapsReady && mapsInitialized && !mapInitFailed && mapLoaded) {
                runCatching {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(point.latitude, point.longitude),
                            15.2f
                        )
                    )
                }
            }
        } else {
            onLocationError("تعذر الحصول على إشارة GPS. تأكد من تفعيل الموقع بالهاتف.")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        isGpsEnabled = LocationHelper.isLocationServiceEnabled(context)
        if (granted) {
            scope.launch { locateAndCenter() }
        } else {
            onLocationError("تم رفض إذن الموقع. يمكنك تفعيله من الإعدادات لتتبع GPS.")
        }
    }

    fun requestGps() {
        val granted = LocationHelper.hasLocationPermission(context)
        hasLocationPermission = granted
        if (granted) {
            scope.launch { locateAndCenter() }
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val isGpsTracking = hasLocationPermission && isGpsEnabled
    val gpsStatusLabel = when {
        !hasLocationPermission -> "فعّل GPS"
        !isGpsEnabled -> "GPS متوقف"
        userLocation != null -> {
            val acc = userLocation.accuracyMeters?.toInt()
            if (acc != null && acc > 0) "GPS مباشر (±${acc}م)" else "GPS مباشر"
        }
        else -> "جارٍ تحديد GPS..."
    }

    if (!mapsReady || mapInitFailed || !mapsInitialized) {
        val hintText = when {
            !isGoogleMapsApiKeyConfigured(context) -> "أضف MAPS_API_KEY لتفعيل خرائط Google الحية"
            mapInitFailed || !mapsReady -> "خريطة الناظور المدمجة مع تتبع GPS"
            else -> "جارٍ تجهيز خرائط Google..."
        }
        Box(modifier = modifier) {
            NadorRadarMap(
                rides = rides,
                selectedRideId = selectedRideId,
                onRidePinClick = onRidePinClick,
                onlineDrivers = onlineDrivers,
                showDriversMode = showDriversMode,
                focusedRoute = focusedRoute?.let { it.pickupKey to it.dropoffKey },
                userLocation = userLocation,
                trackedDriverLocation = trackedDriverLocation,
                trackedDriverLabel = trackedDriverLabel,
                isGpsTracking = isGpsTracking,
                gpsStatusLabel = gpsStatusLabel,
                onGpsChipClick = ::requestGps,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            GpsFloatingButton(
                isLocating = isLocating,
                isTracking = isGpsTracking && userLocation != null,
                onClick = ::requestGps,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            )
        }
        return
    }

    val darkMapStyle = remember {
        runCatching { MapStyleOptions(DARK_MAP_STYLE_JSON) }.getOrNull()
    }
    val canShowMyLocation = hasLocationPermission && LocationHelper.hasLocationPermission(context)

    val greenIcon = remember(mapLoaded) {
        if (mapLoaded) safeDefaultMarker(BitmapDescriptorFactory.HUE_GREEN) else null
    }
    val redIcon = remember(mapLoaded) {
        if (mapLoaded) safeDefaultMarker(BitmapDescriptorFactory.HUE_RED) else null
    }
    val azureIcon = remember(mapLoaded) {
        if (mapLoaded) safeDefaultMarker(BitmapDescriptorFactory.HUE_AZURE) else null
    }
    val yellowIcon = remember(mapLoaded) {
        if (mapLoaded) safeDefaultMarker(BitmapDescriptorFactory.HUE_YELLOW) else null
    }
    val cyanIcon = remember(mapLoaded) {
        if (mapLoaded) safeDefaultMarker(BitmapDescriptorFactory.HUE_CYAN) else null
    }

    LaunchedEffect(focusedRoute, mapLoaded) {
        if (mapLoaded && focusedRoute != null) {
            runCatching {
                val p1 = focusedRoute.resolvePickupLatLng()
                val p2 = focusedRoute.resolveDropoffLatLng()
                val bounds = LatLngBounds.builder().include(p1).include(p2).build()
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 90))
            }
        }
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        color = brand.mapLand,
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GoogleMap(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("google_map_view"),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = canShowMyLocation,
                    mapStyleOptions = darkMapStyle
                ),
                uiSettings = MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = false,
                    compassEnabled = true,
                    mapToolbarEnabled = false
                ),
                onMapLoaded = { mapLoaded = true }
            ) {
                if (mapLoaded) {
                    if (focusedRoute != null) {
                        val pickupPt = focusedRoute.resolvePickupLatLng()
                        val dropoffPt = focusedRoute.resolveDropoffLatLng()
                        Polyline(
                            points = listOf(pickupPt, dropoffPt),
                            color = colorScheme.primary,
                            width = 10f
                        )
                        androidx.compose.runtime.key("pickup_${focusedRoute.pickupKey}") {
                            Marker(
                                state = rememberUpdatedMarkerState(position = pickupPt),
                                title = "الانطلاق",
                                snippet = focusedRoute.pickupLabel,
                                icon = greenIcon
                            )
                        }
                        androidx.compose.runtime.key("dropoff_${focusedRoute.dropoffKey}") {
                            Marker(
                                state = rememberUpdatedMarkerState(position = dropoffPt),
                                title = "الوجهة",
                                snippet = focusedRoute.dropoffLabel,
                                icon = redIcon
                            )
                        }
                    } else if (showDriversMode) {
                        onlineDrivers.take(20).forEachIndexed { index, driver ->
                            val markerKey = driver.driverId.ifBlank { "driver_$index" }
                            val pos = if (driver.lat != null && driver.lng != null) {
                                LatLng(driver.lat, driver.lng)
                            } else {
                                val lm = NadorLocations.find(driver.zoneKey) ?: NadorLocations.all.first()
                                LatLng(lm.lat, lm.lng)
                            }
                            val taxiType = TaxiType.safeValueOf(driver.taxiType)
                            androidx.compose.runtime.key(markerKey) {
                                Marker(
                                    state = rememberUpdatedMarkerState(position = pos),
                                    title = driver.displayName.ifBlank { "سائق طاكسي" },
                                    snippet = "${taxiType.labelAr} • ${driver.preferredZone}",
                                    icon = if (taxiType == TaxiType.PETIT) redIcon else azureIcon
                                )
                            }
                        }
                    } else {
                        rides.take(20).forEachIndexed { index, ride ->
                            val markerKey = ride.id.ifBlank { "ride_$index" }
                            val pos = if (ride.pickupLat != null && ride.pickupLng != null) {
                                LatLng(ride.pickupLat, ride.pickupLng)
                            } else {
                                val lm = NadorLocations.find(ride.pickupKey) ?: NadorLocations.all.first()
                                LatLng(lm.lat, lm.lng)
                            }
                            val isSelected = ride.id == selectedRideId
                            androidx.compose.runtime.key(markerKey) {
                                Marker(
                                    state = rememberUpdatedMarkerState(position = pos),
                                    title = "${ride.offeredFareDh} د.م. • ${ride.passengerName}",
                                    snippet = "${ride.pickupArea} ← ${ride.dropoffArea}",
                                    icon = when {
                                        isSelected -> yellowIcon
                                        TaxiType.safeValueOf(ride.taxiType) == TaxiType.PETIT -> redIcon
                                        else -> cyanIcon
                                    },
                                    onClick = {
                                        onRidePinClick(ride)
                                        false
                                    }
                                )
                            }
                        }
                    }

                    // Soft live GPS accuracy halo on Google Map
                    if (userLocation != null) {
                        val userLatLng = LatLng(userLocation.latitude, userLocation.longitude)
                        Circle(
                            center = userLatLng,
                            radius = (userLocation.accuracyMeters ?: 35f).toDouble().coerceIn(20.0, 250.0),
                            fillColor = Color(0xFF2196F3).copy(alpha = 0.14f),
                            strokeColor = Color(0xFF2196F3).copy(alpha = 0.55f),
                            strokeWidth = 2f
                        )
                    }

                    // Show tracked active driver marker during an active ride
                    if (trackedDriverLocation != null) {
                        androidx.compose.runtime.key("tracked_driver_live") {
                            Marker(
                                state = rememberUpdatedMarkerState(
                                    position = LatLng(
                                        trackedDriverLocation.latitude,
                                        trackedDriverLocation.longitude
                                    )
                                ),
                                title = trackedDriverLabel ?: "موقع السائق المباشر",
                                icon = azureIcon
                            )
                        }
                    }

                    // Show user GPS marker if myLocationEnabled is false but userLocation was captured
                    if (!canShowMyLocation && userLocation != null) {
                        androidx.compose.runtime.key("user_location") {
                            Marker(
                                state = rememberUpdatedMarkerState(
                                    position = LatLng(userLocation.latitude, userLocation.longitude)
                                ),
                                title = "موقعك الحالي",
                                icon = greenIcon
                            )
                        }
                    }
                }
            }

            // Legend pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surface.copy(alpha = 0.9f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = when {
                        focusedRoute != null -> "مسار الرحلة • خرائط Google"
                        showDriversMode -> "سائقون متصلون (${onlineDrivers.size}) • الناظور"
                        else -> "طلبات الناظور (${rides.size}) • خرائط Google"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            }

            // Live GPS Status Pill (Top-End)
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
                onClick = ::requestGps,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .testTag("map_gps_status_chip")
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

            GpsFloatingButton(
                isLocating = isLocating,
                isTracking = isGpsTracking && userLocation != null,
                onClick = ::requestGps,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            )
        }
    }
}

@Composable
private fun GpsFloatingButton(
    isLocating: Boolean,
    isTracking: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        IconButton(
            onClick = onClick,
            enabled = !isLocating,
            modifier = Modifier.testTag("map_my_location_button")
        ) {
            if (isLocating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = if (isTracking) Icons.Rounded.GpsFixed else Icons.Rounded.MyLocation,
                    contentDescription = "تحديد موقعي عبر GPS",
                    tint = if (isTracking) Color(0xFF2196F3) else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RideBid
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.SosAlert
import com.example.i18n.tr
import com.example.data.TaxiType
import com.example.location.GeoPoint
import com.example.location.LocationHelper
import com.example.location.RoadRoute
import com.example.location.RoadRouteHelper
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.io.File

private val ESRI_WORLD_STREET_MAP = object : XYTileSource(
    "EsriWorldStreetMap",
    0,
    18,
    256,
    "",
    arrayOf(
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/",
        "https://services.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"
    ),
    "Tiles © Esri — OpenStreetMap contributors"
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        return "$baseUrl$z/$y/$x"
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun NadorOsmMap(
    rides: List<RideRequest>,
    selectedRideId: String?,
    onRidePinClick: (RideRequest) -> Unit,
    modifier: Modifier = Modifier,
    onlineDrivers: List<OnlineDriver> = emptyList(),
    negotiatingBids: List<RideBid> = emptyList(),
    showDriversMode: Boolean = false,
    focusedRoute: FocusedRoutePoints? = null,
    activeRideStatus: RideStatus? = null,
    userLocation: GeoPoint? = null,
    trackedDriverLocation: GeoPoint? = null,
    trackedDriverLabel: String? = null,
    sosAlerts: List<SosAlert> = emptyList(),
    focusedSosAlertId: String? = null,
    fullBleed: Boolean = false,
    hideLegend: Boolean = false,
    hideGpsChip: Boolean = false,
    bottomOverlayPadding: Dp = 10.dp,
    onLocationDetected: (GeoPoint) -> Unit = {},
    onLocationError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val brand = TaxiNadorThemeExtras.brandColors
    val colorScheme = MaterialTheme.colorScheme

    // Configure OSMDroid once with larger tile cache & purge old poisoned Carto watermark tiles
    remember(context) {
        val cfg = Configuration.getInstance()
        val appCtx = context.applicationContext
        val baseDir = File(appCtx.cacheDir, "osmdroid").apply { mkdirs() }
        val tileDir = File(baseDir, "tiles").apply { mkdirs() }
        runCatching {
            val staleCartoDir = File(tileDir, "CartoVoyagerHD")
            if (staleCartoDir.exists()) staleCartoDir.deleteRecursively()
        }
        cfg.osmdroidBasePath = baseDir
        cfg.osmdroidTileCache = tileDir
        cfg.userAgentValue = "TaxiNador/${BuildConfig.VERSION_NAME} (${appCtx.packageName})"
        cfg.cacheMapTileCount = 260
        cfg.tileDownloadThreads = 4
        cfg.tileFileSystemThreads = 2
        cfg.tileDownloadMaxQueueSize = 40
        cfg.tileFileSystemCacheMaxBytes = 150L * 1024L * 1024L
        true
    }

    val userDotDrawable = remember(context) { createUserBlueDotDrawable(context) }
    val badgeDrawableCache = remember(context) { mutableMapOf<String, BitmapDrawable>() }
    fun cachedBadge(key: String, create: () -> BitmapDrawable): BitmapDrawable {
        if (badgeDrawableCache.size > 100) badgeDrawableCache.clear()
        return badgeDrawableCache.getOrPut(key, create)
    }

    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }
    var isGpsEnabled by remember {
        mutableStateOf(LocationHelper.isLocationServiceEnabled(context))
    }
    var isLocating by remember { mutableStateOf(false) }
    var followUser by remember { mutableStateOf(false) }
    var hasAutoCenteredInitial by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Real road routes fetched asynchronously via OSRM
    var primaryRoadRoute by remember { mutableStateOf<RoadRoute?>(null) }
    var tripRoadRoute by remember { mutableStateOf<RoadRoute?>(null) }

    // Refresh permission and GPS toggle state whenever user returns from Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasLocationPermission = LocationHelper.hasLocationPermission(context)
                    isGpsEnabled = LocationHelper.isLocationServiceEnabled(context)
                    mapViewRef?.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    mapViewRef?.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            badgeDrawableCache.clear()
            runCatching { mapViewRef?.onDetach() }
        }
    }

    // Resolve route coordinates safely
    val pickupPoint: GeoPoint? = remember(focusedRoute) {
        focusedRoute?.resolvePickupLatLng()
    }
    val dropoffPoint: GeoPoint? = remember(focusedRoute) {
        focusedRoute?.resolveDropoffLatLng()
    }

    // Quantize live driver GPS so OSRM isn't spammed on tiny <40m jitter
    val driverRouteBucket = trackedDriverLocation?.let {
        "${(it.latitude * 2500).toInt()}_${(it.longitude * 2500).toInt()}"
    }

    // Fetch real street path for pickup -> dropoff
    LaunchedEffect(pickupPoint, dropoffPoint) {
        if (pickupPoint != null && dropoffPoint != null) {
            tripRoadRoute = RoadRouteHelper.fetchDrivingRoute(pickupPoint, dropoffPoint)
        } else {
            tripRoadRoute = null
        }
    }

    // Fetch live approach/active street path from moving driver (or user driver)
    val liveFrom: GeoPoint? = when {
        activeRideStatus == RideStatus.IN_PROGRESS && trackedDriverLocation != null -> trackedDriverLocation
        activeRideStatus == RideStatus.IN_PROGRESS && userLocation != null -> userLocation
        activeRideStatus in listOf(RideStatus.ACCEPTED, RideStatus.EN_ROUTE, RideStatus.ARRIVED) && trackedDriverLocation != null -> trackedDriverLocation
        else -> null
    }
    val liveTo: GeoPoint? = when {
        activeRideStatus == RideStatus.IN_PROGRESS -> dropoffPoint
        activeRideStatus in listOf(RideStatus.ACCEPTED, RideStatus.EN_ROUTE, RideStatus.ARRIVED) -> pickupPoint
        else -> null
    }

    val liveFromBucket = liveFrom?.let {
        "${(it.latitude * 2500).toInt()}_${(it.longitude * 2500).toInt()}"
    }

    LaunchedEffect(liveFromBucket, liveTo, activeRideStatus) {
        if (liveFrom != null && liveTo != null) {
            primaryRoadRoute = RoadRouteHelper.fetchDrivingRoute(liveFrom, liveTo)
        } else {
            primaryRoadRoute = null
        }
    }

    // Smooth helper to fit camera to current points
    fun fitMapToContext(map: MapView?) {
        val target = map ?: return
        val pts = mutableListOf<OsmGeoPoint>()
        if (pickupPoint != null) pts.add(OsmGeoPoint(pickupPoint.latitude, pickupPoint.longitude))
        if (dropoffPoint != null) pts.add(OsmGeoPoint(dropoffPoint.latitude, dropoffPoint.longitude))
        if (trackedDriverLocation != null) pts.add(OsmGeoPoint(trackedDriverLocation.latitude, trackedDriverLocation.longitude))
        if (pts.isEmpty() && userLocation != null) {
            pts.add(OsmGeoPoint(userLocation.latitude, userLocation.longitude))
        }
        target.post {
            runCatching {
                when {
                    pts.size >= 2 -> {
                        val box = BoundingBox.fromGeoPointsSafe(pts)
                        val padded = box.increaseByScale(1.38f)
                        target.zoomToBoundingBox(padded, true, 64)
                    }
                    pts.size == 1 -> {
                        target.controller.animateTo(pts.first(), 15.8, 450L)
                    }
                    else -> {
                        target.controller.animateTo(
                            OsmGeoPoint(LocationHelper.NADOR_CENTER.latitude, LocationHelper.NADOR_CENTER.longitude),
                            13.8,
                            450L
                        )
                    }
                }
            }
        }
    }

    // Auto-fit when focused route changes
    LaunchedEffect(focusedRoute?.pickupKey, focusedRoute?.dropoffKey, mapViewRef, driverRouteBucket != null) {
        val map = mapViewRef ?: return@LaunchedEffect
        if (focusedRoute != null && !followUser) {
            fitMapToContext(map)
        }
    }

    // Center smoothly on user when following or on first GPS fix
    LaunchedEffect(userLocation, mapViewRef, followUser) {
        val map = mapViewRef ?: return@LaunchedEffect
        val pt = userLocation ?: return@LaunchedEffect
        if (followUser || (!hasAutoCenteredInitial && focusedRoute == null)) {
            hasAutoCenteredInitial = true
            map.post {
                runCatching {
                    map.controller.animateTo(OsmGeoPoint(pt.latitude, pt.longitude), 15.6, 400L)
                }
            }
        }
    }

    // Auto-zoom straight to a colleague's SOS distress coordinates when tapped from banner/notification
    LaunchedEffect(focusedSosAlertId, sosAlerts, mapViewRef) {
        val targetId = focusedSosAlertId ?: return@LaunchedEffect
        val map = mapViewRef ?: return@LaunchedEffect
        val alert = sosAlerts.firstOrNull { it.id == targetId || it.driverId == targetId } ?: return@LaunchedEffect
        followUser = false
        map.post {
            runCatching {
                map.controller.animateTo(OsmGeoPoint(alert.lat, alert.lng), 17.0, 500L)
            }
        }
    }

    // Drive pulsing/flashing SOS rings ONLY when there is at least one active SOS alert
    // Quantize to 8 steps/sec so OSMDroid doesn't tear down & rebuild overlays 60 times/sec
    val sosPulsePhase = if (sosAlerts.isNotEmpty()) {
        val infiniteTransition = rememberInfiniteTransition(label = "sos_pulse")
        val rawPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sos_pulse_phase"
        ).value
        (rawPhase * 8f).toInt() / 8f
    } else {
        0f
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
            followUser = true
            mapViewRef?.post {
                runCatching {
                    mapViewRef?.controller?.animateTo(
                        OsmGeoPoint(point.latitude, point.longitude),
                        16.2,
                        450L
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
        !hasLocationPermission -> tr("فعّل GPS", "Activer GPS", "Enable GPS")
        !isGpsEnabled -> tr("GPS متوقف", "GPS coupé", "GPS off")
        userLocation != null -> {
            val acc = userLocation.accuracyMeters?.toInt()
            if (acc != null && acc > 0) {
                tr("GPS مباشر (±${acc}م)", "GPS direct (±${acc}m)", "Live GPS (±${acc}m)")
            } else {
                tr("GPS مباشر", "GPS direct", "Live GPS")
            }
        }
        else -> tr("جارٍ تحديد GPS...", "Recherche GPS...", "Finding GPS...")
    }

    // Live ETA/Distance badge text during an active ride
    val currentPrimaryRoute = primaryRoadRoute
    val currentTripRoute = tripRoadRoute
    val activeRoute = currentPrimaryRoute ?: currentTripRoute
    val etaBannerText = when {
        activeRideStatus == RideStatus.IN_PROGRESS && activeRoute != null -> tr(
            "الوجهة: ${activeRoute.distanceKm} كم • ~${activeRoute.durationMinutes} د",
            "Destination : ${activeRoute.distanceKm} km • ~${activeRoute.durationMinutes} min",
            "Destination: ${activeRoute.distanceKm} km • ~${activeRoute.durationMinutes} min"
        )
        activeRideStatus == RideStatus.ARRIVED -> tr(
            "وصل السائق إلى نقطة الانطلاق!",
            "Le chauffeur est arrivé !",
            "Driver has arrived at pickup!"
        )
        activeRideStatus in listOf(RideStatus.ACCEPTED, RideStatus.EN_ROUTE) && currentPrimaryRoute != null -> tr(
            "السائق يبعد ${currentPrimaryRoute.distanceKm} كم • ~${currentPrimaryRoute.durationMinutes} د",
            "Chauffeur à ${currentPrimaryRoute.distanceKm} km • ~${currentPrimaryRoute.durationMinutes} min",
            "Driver ${currentPrimaryRoute.distanceKm} km away • ~${currentPrimaryRoute.durationMinutes} min"
        )
        focusedRoute != null && currentTripRoute != null -> tr(
            "المسافة: ${currentTripRoute.distanceKm} كم • ~${currentTripRoute.durationMinutes} د",
            "Distance : ${currentTripRoute.distanceKm} km • ~${currentTripRoute.durationMinutes} min",
            "Distance: ${currentTripRoute.distanceKm} km • ~${currentTripRoute.durationMinutes} min"
        )
        else -> null
    }

    Surface(
        modifier = if (fullBleed) {
            modifier
        } else {
            modifier
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(22.dp))
        },
        color = brand.mapLand,
        tonalElevation = if (fullBleed) 0.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("osm_real_map_view"),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                        setTileSource(ESRI_WORLD_STREET_MAP)
                        setMultiTouchControls(true)
                        isFlingEnabled = true
                        // Scale 256px Esri tiles cleanly to screen DPI so Arabic/French street labels stay legible
                        isTilesScaledToDpi = true
                        tilesScaleFactor = 1.0f
                        overlayManager.tilesOverlay.loadingBackgroundColor = AndroidColor.parseColor("#ECEEF2")
                        overlayManager.tilesOverlay.loadingLineColor = AndroidColor.parseColor("#DDE1E7")
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        minZoomLevel = 10.5
                        maxZoomLevel = 19.0
                        controller.setZoom(14.5)
                        controller.setCenter(
                            OsmGeoPoint(
                                LocationHelper.NADOR_CENTER.latitude,
                                LocationHelper.NADOR_CENTER.longitude
                            )
                        )
                        // Prevent parent LazyColumn from hijacking map drag/zoom gestures
                        setOnTouchListener { v, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                    followUser = false
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            false
                        }
                        onResume()
                        mapViewRef = this
                    }
                },
                update = { map ->
                    map.overlays.clear()

                    // 1) Trip Route Polyline (pickup -> dropoff) with crisp white outer casing
                    val tripPts = tripRoadRoute?.points
                        ?: if (pickupPoint != null && dropoffPoint != null) listOf(pickupPoint, dropoffPoint) else emptyList()
                    if (tripPts.size >= 2) {
                        val osmTripPts = tripPts.map { OsmGeoPoint(it.latitude, it.longitude) }
                        val isDimmed = primaryRoadRoute != null && activeRideStatus != RideStatus.IN_PROGRESS
                        if (!isDimmed) {
                            val tripCasing = Polyline(map).apply {
                                setPoints(osmTripPts)
                                outlinePaint.isAntiAlias = true
                                outlinePaint.color = AndroidColor.WHITE
                                outlinePaint.strokeWidth = 17f
                                outlinePaint.strokeCap = Paint.Cap.ROUND
                                outlinePaint.strokeJoin = Paint.Join.ROUND
                            }
                            map.overlays.add(tripCasing)
                        }
                        val tripLine = Polyline(map).apply {
                            setPoints(osmTripPts)
                            outlinePaint.isAntiAlias = true
                            outlinePaint.color = if (isDimmed) {
                                AndroidColor.parseColor("#88666E7A")
                            } else {
                                AndroidColor.parseColor("#D9202C")
                            }
                            outlinePaint.strokeWidth = if (isDimmed) 7f else 11f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                        }
                        map.overlays.add(tripLine)
                    }

                    // 2) Live Approach/Active Polyline (driver live GPS -> pickup or destination)
                    val livePts = primaryRoadRoute?.points.orEmpty()
                    if (livePts.size >= 2) {
                        val osmLivePts = livePts.map { OsmGeoPoint(it.latitude, it.longitude) }
                        val liveCasing = Polyline(map).apply {
                            setPoints(osmLivePts)
                            outlinePaint.isAntiAlias = true
                            outlinePaint.color = AndroidColor.WHITE
                            outlinePaint.strokeWidth = 18f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                        }
                        val liveLine = Polyline(map).apply {
                            setPoints(osmLivePts)
                            outlinePaint.isAntiAlias = true
                            outlinePaint.color = AndroidColor.parseColor("#1976D2")
                            outlinePaint.strokeWidth = 12f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                        }
                        map.overlays.add(liveCasing)
                        map.overlays.add(liveLine)
                    }

                    // 3) User GPS Accuracy Halo & Blue Dot
                    if (userLocation != null) {
                        val center = OsmGeoPoint(userLocation.latitude, userLocation.longitude)
                        val radiusMeters = (userLocation.accuracyMeters ?: 35f).toDouble().coerceIn(18.0, 220.0)
                        val accuracyCircle = Polygon(map).apply {
                            points = Polygon.pointsAsCircle(center, radiusMeters)
                            fillPaint.color = AndroidColor.parseColor("#2A2196F3")
                            outlinePaint.color = AndroidColor.parseColor("#882196F3")
                            outlinePaint.strokeWidth = 2.5f
                        }
                        map.overlays.add(accuracyCircle)

                        val userMarker = Marker(map).apply {
                            position = center
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = "موقعك الحالي"
                            icon = userDotDrawable
                        }
                        map.overlays.add(userMarker)
                    }

                    // 4) Pickup & Dropoff Markers (Active Ride or Passenger Route)
                    if (focusedRoute != null && pickupPoint != null && dropoffPoint != null) {
                        val startMarker = Marker(map).apply {
                            position = OsmGeoPoint(pickupPoint.latitude, pickupPoint.longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = "نقطة الانطلاق"
                            snippet = focusedRoute.pickupLabel
                            icon = cachedBadge("pin|انطلاق|#1B8E4B") {
                                createPinBadgeDrawable(
                                    context = context,
                                    label = "انطلاق",
                                    fillHex = "#1B8E4B"
                                )
                            }
                        }
                        val endMarker = Marker(map).apply {
                            position = OsmGeoPoint(dropoffPoint.latitude, dropoffPoint.longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = "الوجهة"
                            snippet = focusedRoute.dropoffLabel
                            icon = cachedBadge("pin|وجهة|#D9202C") {
                                createPinBadgeDrawable(
                                    context = context,
                                    label = "وجهة",
                                    fillHex = "#D9202C"
                                )
                            }
                        }
                        map.overlays.add(startMarker)
                        map.overlays.add(endMarker)
                    }

                    // 5) Tracked Live Driver Taxi Marker (real-time moving taxi during accepted ride!)
                    if (trackedDriverLocation != null) {
                        val trackedLabel = trackedDriverLabel?.take(12)?.ifBlank { "طاكسي" } ?: "طاكسي"
                        val driverMarker = Marker(map).apply {
                            position = OsmGeoPoint(
                                trackedDriverLocation.latitude,
                                trackedDriverLocation.longitude
                            )
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            title = trackedDriverLabel ?: "موقع السائق المباشر"
                            icon = cachedBadge("taxi|$trackedLabel|#D9202C|#10B981") {
                                createTaxiBadgeDrawable(
                                    context = context,
                                    label = trackedLabel,
                                    bgHex = "#D9202C",
                                    ringHex = "#10B981"
                                )
                            }
                        }
                        map.overlays.add(driverMarker)
                    }

                    // 6) Negotiating Drivers ONLY (drivers who submitted an offer or raised fare for passenger)
                    if (negotiatingBids.isNotEmpty()) {
                        val driversById = onlineDrivers.associateBy { it.driverId }
                        negotiatingBids.take(20).forEachIndexed { idx, bid ->
                            val onlineDriver = driversById[bid.driverId]
                            val pt = when {
                                onlineDriver?.lat != null && onlineDriver.lng != null ->
                                    OsmGeoPoint(onlineDriver.lat, onlineDriver.lng)
                                onlineDriver != null -> {
                                    val lm = NadorLocations.find(onlineDriver.zoneKey) ?: NadorLocations.all.first()
                                    OsmGeoPoint(lm.lat, lm.lng)
                                }
                                pickupPoint != null -> {
                                    val offsetLat = ((idx % 3) - 1) * 0.0012
                                    val offsetLng = ((idx / 3) - 0.5) * 0.0012
                                    OsmGeoPoint(pickupPoint.latitude + offsetLat, pickupPoint.longitude + offsetLng)
                                }
                                else -> OsmGeoPoint(LocationHelper.NADOR_CENTER.latitude, LocationHelper.NADOR_CENTER.longitude)
                            }
                            val taxiType = TaxiType.safeValueOf(bid.taxiType)
                            val badgeLabel = "${bid.bidFareDh} د"
                            val bgHex = if (taxiType == TaxiType.PETIT) "#D9202C" else "#0F766E"
                            val marker = Marker(map).apply {
                                position = pt
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                title = "${bid.driverName} • ${bid.bidFareDh} د.م."
                                snippet = "${taxiType.labelAr} • وصول خلال ${bid.etaMinutes} د"
                                icon = cachedBadge("bidTaxi|$badgeLabel|$bgHex|#F59E0B") {
                                    createTaxiBadgeDrawable(
                                        context = context,
                                        label = badgeLabel,
                                        bgHex = bgHex,
                                        ringHex = "#F59E0B"
                                    )
                                }
                            }
                            map.overlays.add(marker)
                        }
                    } else if (showDriversMode) {
                        onlineDrivers.take(20).forEach { driver ->
                            val pt = if (driver.lat != null && driver.lng != null) {
                                OsmGeoPoint(driver.lat, driver.lng)
                            } else {
                                val lm = NadorLocations.find(driver.zoneKey) ?: NadorLocations.all.first()
                                OsmGeoPoint(lm.lat, lm.lng)
                            }
                            val taxiType = TaxiType.safeValueOf(driver.taxiType)
                            val taxiBadgeLabel = driver.taxiNumber.ifBlank { if (taxiType == TaxiType.PETIT) "ص" else "ك" }
                            val taxiBgHex = if (taxiType == TaxiType.PETIT) "#D9202C" else "#0F766E"
                            val marker = Marker(map).apply {
                                position = pt
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                title = driver.displayName.ifBlank { "سائق طاكسي" }
                                snippet = "${taxiType.labelAr} • ${driver.preferredZone}"
                                icon = cachedBadge("taxi|$taxiBadgeLabel|$taxiBgHex|#10B981") {
                                    createTaxiBadgeDrawable(
                                        context = context,
                                        label = taxiBadgeLabel,
                                        bgHex = taxiBgHex,
                                        ringHex = "#10B981"
                                    )
                                }
                            }
                            map.overlays.add(marker)
                        }
                    }

                    // 7) Open Rides Mode (Driver Radar browsing requests)
                    if (focusedRoute == null && !showDriversMode && negotiatingBids.isEmpty()) {
                        rides.take(20).forEach { ride ->
                            val pt = if (ride.pickupLat != null && ride.pickupLng != null) {
                                OsmGeoPoint(ride.pickupLat, ride.pickupLng)
                            } else {
                                val lm = NadorLocations.find(ride.pickupKey) ?: NadorLocations.all.first()
                                OsmGeoPoint(lm.lat, lm.lng)
                            }
                            val isSelected = ride.id == selectedRideId
                            val taxiType = TaxiType.safeValueOf(ride.taxiType)
                            val bgHex = when {
                                isSelected -> "#F59E0B"
                                taxiType == TaxiType.PETIT -> "#D9202C"
                                else -> "#0F766E"
                            }
                            val pinLabel = "${ride.offeredFareDh} د"
                            val marker = Marker(map).apply {
                                position = pt
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                title = "${ride.offeredFareDh} د.م. • ${ride.passengerName}"
                                snippet = "${ride.pickupArea} ← ${ride.dropoffArea}"
                                icon = cachedBadge("pin|$pinLabel|$bgHex") {
                                    createPinBadgeDrawable(
                                        context = context,
                                        label = pinLabel,
                                        fillHex = bgHex
                                    )
                                }
                                setOnMarkerClickListener { _, _ ->
                                    onRidePinClick(ride)
                                    false
                                }
                            }
                            map.overlays.add(marker)
                        }
                    }

                    // 8) Flashing Emergency SOS Distress Markers (class-isolated drivers only)
                    if (sosAlerts.isNotEmpty()) {
                        val pulseAlpha1 = ((1f - sosPulsePhase) * 165).toInt().coerceIn(0, 200)
                        val pulseAlpha2 = ((1f - ((sosPulsePhase + 0.5f) % 1f)) * 165).toInt().coerceIn(0, 200)
                        val radius1 = 45.0 + sosPulsePhase * 220.0
                        val radius2 = 45.0 + ((sosPulsePhase + 0.5f) % 1f) * 220.0
                        val blinkAlt = sosPulsePhase < 0.5f

                        sosAlerts.forEach { alert ->
                            val center = OsmGeoPoint(alert.lat, alert.lng)
                            val ring1 = Polygon(map).apply {
                                points = Polygon.pointsAsCircle(center, radius1)
                                fillPaint.color = AndroidColor.argb((pulseAlpha1 * 0.45f).toInt(), 220, 38, 38)
                                outlinePaint.color = AndroidColor.argb(pulseAlpha1, 220, 38, 38)
                                outlinePaint.strokeWidth = 5f
                            }
                            val ring2 = Polygon(map).apply {
                                points = Polygon.pointsAsCircle(center, radius2)
                                fillPaint.color = AndroidColor.argb((pulseAlpha2 * 0.35f).toInt(), 239, 68, 68)
                                outlinePaint.color = AndroidColor.argb(pulseAlpha2, 239, 68, 68)
                                outlinePaint.strokeWidth = 4f
                            }
                            map.overlays.add(ring1)
                            map.overlays.add(ring2)

                            val taxiSuffix = if (alert.taxiNumber.isNotBlank()) " #${alert.taxiNumber}" else ""
                            val whereText = alert.area.ifBlank { "${"%.5f".format(alert.lat)}, ${"%.5f".format(alert.lng)}" }
                            val sosMarker = Marker(map).apply {
                                position = center
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                title = "SOS • ${alert.driverName}$taxiSuffix"
                                snippet = buildString {
                                    append(whereText)
                                    if (alert.note.isNotBlank()) append(" • ${alert.note}")
                                }
                                icon = cachedBadge("sos|${alert.taxiNumber}|$blinkAlt") {
                                    createSosBadgeDrawable(
                                        context = context,
                                        taxiNumber = alert.taxiNumber,
                                        blinkAlt = blinkAlt
                                    )
                                }
                            }
                            map.overlays.add(sosMarker)
                        }
                    }

                    map.invalidate()
                }
            )

            // Top-Start Legend pill
            if (!hideLegend) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.surface.copy(alpha = 0.92f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = when {
                            trackedDriverLocation != null -> "تتبع مباشر • خريطة الناظور"
                            negotiatingBids.isNotEmpty() -> "عروض السائقين (${negotiatingBids.size})"
                            focusedRoute != null -> "مسار الرحلة • خريطة حقيقية"
                            showDriversMode -> "سائقون متصلون (${onlineDrivers.size})"
                            else -> "طلبات الناظور (${rides.size})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                }
            }

            // Top-End Clickable Live GPS Status Pill
            if (!hideGpsChip) {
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
                    color = colorScheme.surface.copy(alpha = 0.94f),
                    onClick = ::requestGps,
                    shadowElevation = 2.dp,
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
            }

            // Bottom-Start Live Distance & ETA Badge
            if (etaBannerText != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = bottomOverlayPadding)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = Color(0xFF1976D2),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = etaBannerText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }

            // Bottom-End Control Stack (Fit Route + My Location GPS)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = bottomOverlayPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (focusedRoute != null || trackedDriverLocation != null) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.surface.copy(alpha = 0.95f),
                        shadowElevation = 4.dp
                    ) {
                        IconButton(
                            onClick = {
                                followUser = false
                                fitMapToContext(mapViewRef)
                            },
                            modifier = Modifier.testTag("map_fit_route_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitScreen,
                                contentDescription = "إظهار المسار بالكامل",
                                tint = colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = ::requestGps,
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
                                imageVector = if (isGpsTracking && userLocation != null) Icons.Rounded.GpsFixed else Icons.Rounded.MyLocation,
                                contentDescription = "تحديد موقعي عبر GPS",
                                tint = if (isGpsTracking && userLocation != null) Color(0xFF1976D2) else colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun createUserBlueDotDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density.coerceAtLeast(2.0f)
    val size = (30 * density).toInt().coerceAtLeast(48)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.color = AndroidColor.parseColor("#332196F3")
    canvas.drawCircle(cx, cy, cx, paint)
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy, cx * 0.62f, paint)
    paint.color = AndroidColor.parseColor("#1976D2")
    canvas.drawCircle(cx, cy, cx * 0.44f, paint)
    return BitmapDrawable(context.resources, bmp).apply { setFilterBitmap(true) }
}

private fun createPinBadgeDrawable(
    context: Context,
    label: String,
    fillHex: String
): BitmapDrawable {
    val density = context.resources.displayMetrics.density.coerceAtLeast(2.0f)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 11.5f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textW = textPaint.measureText(label)
    val h = (28 * density).toInt().coerceAtLeast(42)
    val w = (textW + 20 * density).toInt().coerceAtLeast((38 * density).toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val rect = RectF(1.5f * density, 1.5f * density, w - 1.5f * density, h - 1.5f * density)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(fillHex)
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    val radius = h / 2f
    canvas.drawRoundRect(rect, radius, radius, bgPaint)
    canvas.drawRoundRect(rect, radius, radius, borderPaint)
    val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, rect.centerX(), baseline, textPaint)
    return BitmapDrawable(context.resources, bmp).apply { setFilterBitmap(true) }
}

private fun createTaxiBadgeDrawable(
    context: Context,
    label: String,
    bgHex: String,
    ringHex: String
): BitmapDrawable {
    val density = context.resources.displayMetrics.density.coerceAtLeast(2.0f)
    val cleanLabel = "TAXI $label".take(11)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 10.5f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textW = textPaint.measureText(cleanLabel)
    val h = (28 * density).toInt().coerceAtLeast(42)
    val w = (textW + 20 * density).toInt().coerceAtLeast((46 * density).toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val rect = RectF(2f * density, 2f * density, w - 2f * density, h - 2f * density)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(bgHex)
        style = Paint.Style.FILL
    }
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(ringHex)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    val radius = h / 2f
    canvas.drawRoundRect(rect, radius, radius, bgPaint)
    canvas.drawRoundRect(rect, radius, radius, ringPaint)
    val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(cleanLabel, rect.centerX(), baseline, textPaint)
    return BitmapDrawable(context.resources, bmp).apply { setFilterBitmap(true) }
}

private fun createSosBadgeDrawable(
    context: Context,
    taxiNumber: String,
    blinkAlt: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val label = if (taxiNumber.isNotBlank()) "🚨 SOS #$taxiNumber" else "🚨 SOS"
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (blinkAlt) AndroidColor.WHITE else AndroidColor.parseColor("#B91C1C")
        textSize = 12f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textW = textPaint.measureText(label)
    val h = (32 * density).toInt().coerceAtLeast(32)
    val w = (textW + 22 * density).toInt().coerceAtLeast((66 * density).toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val rect = RectF(2f * density, 2f * density, w - 2f * density, h - 2f * density)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (blinkAlt) AndroidColor.parseColor("#DC2626") else AndroidColor.parseColor("#FEF2F2")
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (blinkAlt) AndroidColor.WHITE else AndroidColor.parseColor("#DC2626")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }
    val radius = h / 2f
    canvas.drawRoundRect(rect, radius, radius, bgPaint)
    canvas.drawRoundRect(rect, radius, radius, borderPaint)
    val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, rect.centerX(), baseline, textPaint)
    return BitmapDrawable(context.resources, bmp)
}

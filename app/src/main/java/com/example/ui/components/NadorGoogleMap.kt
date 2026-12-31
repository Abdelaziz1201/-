package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.NadorLocations
import com.example.data.OnlineDriver
import com.example.data.RideRequest
import com.example.data.RideStatus
import com.example.data.SosAlert
import com.example.location.GeoPoint
import com.google.android.gms.maps.model.LatLng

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

/**
 * Renders the real interactive OpenStreetMap map of Nador with OSRM road routing
 * and live real-time GPS tracking (zero API key or billing required).
 */
@Composable
fun NadorGoogleMap(
    rides: List<RideRequest>,
    selectedRideId: String?,
    onRidePinClick: (RideRequest) -> Unit,
    modifier: Modifier = Modifier,
    onlineDrivers: List<OnlineDriver> = emptyList(),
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
    NadorOsmMap(
        rides = rides,
        selectedRideId = selectedRideId,
        onRidePinClick = onRidePinClick,
        modifier = modifier,
        onlineDrivers = onlineDrivers,
        showDriversMode = showDriversMode,
        focusedRoute = focusedRoute,
        activeRideStatus = activeRideStatus,
        userLocation = userLocation,
        trackedDriverLocation = trackedDriverLocation,
        trackedDriverLabel = trackedDriverLabel,
        sosAlerts = sosAlerts,
        focusedSosAlertId = focusedSosAlertId,
        fullBleed = fullBleed,
        hideLegend = hideLegend,
        hideGpsChip = hideGpsChip,
        bottomOverlayPadding = bottomOverlayPadding,
        onLocationDetected = onLocationDetected,
        onLocationError = onLocationError
    )
}

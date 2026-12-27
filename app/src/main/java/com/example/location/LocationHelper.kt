package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class ResolvedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val key: String = "CUSTOM"
)

object LocationHelper {
    // Nador city center (ساحة التحرير)
    val NADOR_CENTER = GeoPoint(35.1681, -2.9335)

    // Bounding box around Greater Nador / Rif Oriental to bias forward geocoding
    private const val NADOR_MIN_LAT = 34.80
    private const val NADOR_MIN_LNG = -3.30
    private const val NADOR_MAX_LAT = 35.40
    private const val NADOR_MAX_LNG = -2.55

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): GeoPoint? {
        if (!hasLocationPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        return try {
            val tokenSource = CancellationTokenSource()
            val fresh: Location? = client.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                tokenSource.token
            ).await()
            val chosen = fresh ?: client.lastLocation.await()
            chosen?.let { GeoPoint(it.latitude, it.longitude) }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            try {
                client.lastLocation.await()?.let { GeoPoint(it.latitude, it.longitude) }
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag("ar-MA"))
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(results: MutableList<Address>) {
                                if (cont.isActive) cont.resume(results)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        })
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lng, 1).orEmpty()
                }
                val address = addresses.firstOrNull() ?: return@withContext null
                formatAddressLabel(address)
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun forwardGeocode(context: Context, rawQuery: String): ResolvedPlace? {
        val query = rawQuery.trim()
        if (query.isEmpty() || !Geocoder.isPresent()) return null
        val scopedQuery = if (query.contains("الناظور") || query.contains("nador", ignoreCase = true)) {
            query
        } else {
            "$query، الناظور، المغرب"
        }
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag("ar-MA"))
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(
                            scopedQuery,
                            3,
                            NADOR_MIN_LAT,
                            NADOR_MIN_LNG,
                            NADOR_MAX_LAT,
                            NADOR_MAX_LNG,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(results: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(results)
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(emptyList())
                                }
                            }
                        )
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(
                        scopedQuery,
                        3,
                        NADOR_MIN_LAT,
                        NADOR_MIN_LNG,
                        NADOR_MAX_LAT,
                        NADOR_MAX_LNG
                    ).orEmpty()
                }
                val best = addresses.firstOrNull { it.hasLatitude() && it.hasLongitude() }
                    ?: return@withContext null
                val formatted = formatAddressLabel(best)
                ResolvedPlace(
                    label = if (formatted.isNotBlank()) formatted else query,
                    latitude = best.latitude,
                    longitude = best.longitude,
                    key = "CUSTOM"
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun formatAddressLabel(address: Address): String {
        val parts = listOfNotNull(
            address.thoroughfare?.takeIf { it.isNotBlank() },
            address.subLocality?.takeIf { it.isNotBlank() },
            address.locality?.takeIf { it.isNotBlank() }
        ).distinct()
        if (parts.isNotEmpty()) {
            return parts.joinToString("، ").take(75)
        }
        val line0 = address.getAddressLine(0)?.takeIf { it.isNotBlank() }
        if (line0 != null) return line0.take(75)
        val feature = address.featureName?.takeIf { it.isNotBlank() }
        return feature?.take(75).orEmpty()
    }

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val roadFactor = 1.25 // approximate urban driving route vs straight line
        val raw = (earthRadiusKm * c * roadFactor).coerceIn(0.5, 200.0)
        return (raw * 10.0).roundToInt() / 10.0
    }
}

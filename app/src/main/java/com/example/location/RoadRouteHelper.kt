package com.example.location

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class RoadRoute(
    val points: List<GeoPoint>,
    val distanceKm: Double,
    val durationMinutes: Int,
    val isRealRoad: Boolean
)

object RoadRouteHelper {
    private const val TAG = "RoadRouteHelper"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Fetches the real driving street route from OpenStreetMap OSRM.
     * Falls back cleanly to a direct segment with haversine distance if offline or unavailable.
     */
    suspend fun fetchDrivingRoute(
        from: GeoPoint,
        to: GeoPoint
    ): RoadRoute = withContext(Dispatchers.IO) {
        val fallbackDist = LocationHelper.distanceKm(from.latitude, from.longitude, to.latitude, to.longitude)
        val fallbackEta = (fallbackDist * 2.5 + 1.0).roundToInt().coerceIn(1, 90)
        val fallback = RoadRoute(
            points = listOf(from, to),
            distanceKm = fallbackDist,
            durationMinutes = fallbackEta,
            isRealRoad = false
        )

        if (fallbackDist < 0.05) return@withContext fallback

        try {
            val url = String.format(
                Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                from.longitude,
                from.latitude,
                to.longitude,
                to.latitude
            )
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TaxiNadorApp/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext fallback
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext fallback

                val json = JSONObject(body)
                if (json.optString("code") != "Ok") return@withContext fallback
                val routes = json.optJSONArray("routes") ?: return@withContext fallback
                if (routes.length() == 0) return@withContext fallback

                val first = routes.getJSONObject(0)
                val distKm = ((first.optDouble("distance", 0.0) / 1000.0) * 10.0).roundToInt() / 10.0
                val etaMin = (first.optDouble("duration", 0.0) / 60.0).roundToInt().coerceIn(1, 120)
                val coords = first.optJSONObject("geometry")?.optJSONArray("coordinates")
                    ?: return@withContext fallback

                val points = ArrayList<GeoPoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val pair = coords.getJSONArray(i)
                    val lng = pair.getDouble(0)
                    val lat = pair.getDouble(1)
                    points.add(GeoPoint(latitude = lat, longitude = lng))
                }
                if (points.size < 2) return@withContext fallback

                RoadRoute(
                    points = points,
                    distanceKm = if (distKm > 0.0) distKm else fallbackDist,
                    durationMinutes = etaMin,
                    isRealRoad = true
                )
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.w(TAG, "OSRM route fetch failed, using fallback", t)
            fallback
        }
    }
}

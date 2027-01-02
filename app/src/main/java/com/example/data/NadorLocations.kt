package com.example.data

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class NadorLandmark(
    val key: String,
    val nameAr: String,
    val shortNameAr: String,
    val zoneType: String, // "CITY" or "SUBURB"
    // Normalized coordinates on our stylized Nador & Marchica Lagoon map canvas
    val mapX: Float,
    val mapY: Float,
    val lat: Double,
    val lng: Double
)

object NadorLocations {
    val all: List<NadorLandmark> = listOf(
        NadorLandmark("CENTRE", "ساحة التحرير (وسط المدينة)", "وسط المدينة", "CITY", 0.44f, 0.46f, 35.1681, -2.9335),
        NadorLandmark("CORNICHE", "كورنيش الناظور (سيدي علي)", "الكورنيش", "CITY", 0.57f, 0.42f, 35.1743, -2.9225),
        NadorLandmark("OULED_MIMOUN", "سوق أولاد ميمون", "أولاد ميمون", "CITY", 0.36f, 0.42f, 35.1712, -2.9428),
        NadorLandmark("HAY_EL_MATAR", "حي المطار", "حي المطار", "CITY", 0.42f, 0.31f, 35.1765, -2.9325),
        NadorLandmark("GARE_ONCF", "محطة القطار (الناظور المدينة)", "محطة القطار", "CITY", 0.49f, 0.56f, 35.1610, -2.9288),
        NadorLandmark("GARE_ROUTIERE", "المحطة الطرقية", "المحطة الطرقية", "CITY", 0.34f, 0.56f, 35.1642, -2.9420),
        NadorLandmark("HOPITAL_HASSANI", "المستشفى الإقليمي الحسني", "المستشفى", "CITY", 0.39f, 0.64f, 35.1560, -2.9378),
        NadorLandmark("HAY_IDARI", "الحي الإداري", "الحي الإداري", "CITY", 0.48f, 0.38f, 35.1740, -2.9310),
        NadorLandmark("MARJANE", "مرجان الناظور", "مرجان", "CITY", 0.55f, 0.63f, 35.1558, -2.9189),
        NadorLandmark("BENI_ANSAR", "بني أنصار (الميناء)", "بني أنصار", "SUBURB", 0.46f, 0.14f, 35.2577, -2.9355),
        NadorLandmark("ATAALAYOUN", "أطلايون (مارتشيكا ميد)", "أطلايون", "SUBURB", 0.72f, 0.28f, 35.2055, -2.8645),
        NadorLandmark("ZEGHANGHANE", "أزغنغان", "أزغنغان", "SUBURB", 0.17f, 0.44f, 35.1565, -3.0010),
        NadorLandmark("BOUARG", "بوعرك", "بوعرك", "SUBURB", 0.68f, 0.72f, 35.0985, -2.8635),
        NadorLandmark("SELOUANE", "سلوان (الكلية)", "سلوان", "SUBURB", 0.42f, 0.80f, 35.0750, -2.9420),
        NadorLandmark("AAROUIT_AIRPORT", "مطار الناظور العروي", "مطار العروي", "SUBURB", 0.28f, 0.90f, 34.9888, -3.0282)
    )

    private val byKey: Map<String, NadorLandmark> = all.associateBy { it.key }

    fun find(key: String): NadorLandmark? = byKey[key]

    fun matchByQuery(query: String): NadorLandmark? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        return all.firstOrNull { lm ->
            lm.nameAr.lowercase().contains(q) || lm.shortNameAr.lowercase().contains(q)
        }
    }

    fun nearestLandmark(lat: Double, lng: Double): NadorLandmark {
        return all.minByOrNull { lm ->
            val dLat = lm.lat - lat
            val dLng = lm.lng - lng
            dLat * dLat + dLng * dLng
        } ?: all.first()
    }

    /**
     * Projects real GPS coordinates (lat, lng) onto the normalized [0..1] Nador canvas
     * using inverse-distance weighting from the 4 nearest Nador landmarks.
     */
    fun projectToMap(lat: Double, lng: Double): Pair<Float, Float> {
        val nearest = all
            .map { lm ->
                val dLat = lm.lat - lat
                val dLng = lm.lng - lng
                lm to (dLat * dLat + dLng * dLng)
            }
            .sortedBy { it.second }
            .take(4)

        val exact = nearest.firstOrNull { it.second < 1e-9 }?.first
        if (exact != null) return exact.mapX to exact.mapY

        var weightSum = 0.0
        var sumX = 0.0
        var sumY = 0.0
        for ((lm, distSq) in nearest) {
            val w = 1.0 / (distSq + 1e-6)
            weightSum += w
            sumX += lm.mapX * w
            sumY += lm.mapY * w
        }
        val x = if (weightSum > 0.0) (sumX / weightSum).toFloat() else 0.44f
        val y = if (weightSum > 0.0) (sumY / weightSum).toFloat() else 0.46f
        return x.coerceIn(0.08f, 0.92f) to y.coerceIn(0.10f, 0.90f)
    }

    fun estimateDistanceKm(fromKey: String, toKey: String): Double {
        if (fromKey == toKey) return 0.5
        val a = byKey[fromKey] ?: return 3.0
        val b = byKey[toKey] ?: return 3.0
        val dx = (a.mapX - b.mapX) * 18.0
        val dy = (a.mapY - b.mapY) * 26.0
        val raw = sqrt(dx * dx + dy * dy)
        val clamped = raw.coerceIn(1.2, 34.0)
        return (clamped * 10.0).roundToInt() / 10.0
    }

    fun suggestedTaxiType(fromKey: String, toKey: String): TaxiType {
        val a = byKey[fromKey]
        val b = byKey[toKey]
        return if (a?.zoneType == "SUBURB" || b?.zoneType == "SUBURB") TaxiType.GRAND else TaxiType.PETIT
    }

    const val MIN_FARE_PETIT_DH = 9
    const val MIN_FARE_GRAND_DH = 10

    fun minFareDh(taxiType: TaxiType): Int =
        if (taxiType == TaxiType.PETIT) MIN_FARE_PETIT_DH else MIN_FARE_GRAND_DH

    fun suggestedFareDh(
        distanceKm: Double,
        taxiType: TaxiType,
        passengers: Int,
        shareMode: TaxiShareMode = TaxiShareMode.SHARED
    ): Int {
        val sharedFare = if (taxiType == TaxiType.PETIT) {
            if (distanceKm <= 2.4 && passengers == 1) {
                MIN_FARE_PETIT_DH
            } else {
                val base = 7.0 + distanceKm * 2.3 + (passengers - 1) * 2.0
                base.roundToInt().coerceIn(MIN_FARE_PETIT_DH, 250)
            }
        } else {
            val base = 15.0 + distanceKm * 3.8 + (passengers - 1) * 4.0
            ((base / 5.0).roundToInt() * 5).coerceIn(MIN_FARE_GRAND_DH, 350)
        }
        if (shareMode == TaxiShareMode.SHARED) return sharedFare
        return if (taxiType == TaxiType.PETIT) {
            (sharedFare * 1.45).roundToInt().coerceIn(15, 320)
        } else {
            (((sharedFare * 1.75) / 5.0).roundToInt() * 5).coerceIn(25, 450)
        }
    }

    fun estimateEtaMinutes(distanceKm: Double): Int {
        return (distanceKm * 2.3 + 2.0).roundToInt().coerceIn(3, 45)
    }

    val operatingZones: List<String> = listOf(
        "وسط المدينة والكورنيش",
        "أولاد ميمون وحي المطار",
        "بني أنصار والميناء",
        "سلوان والكلية",
        "أزغنغان",
        "بوعرك وأطلايون",
        "مطار الناظور العروي"
    )

    fun zoneKeyFor(preferredZone: String): String = when {
        preferredZone.contains("بني أنصار") -> "BENI_ANSAR"
        preferredZone.contains("أولاد ميمون") -> "OULED_MIMOUN"
        preferredZone.contains("المطار") && !preferredZone.contains("العروي") -> "HAY_EL_MATAR"
        preferredZone.contains("سلوان") -> "SELOUANE"
        preferredZone.contains("أزغنغان") -> "ZEGHANGHANE"
        preferredZone.contains("بوعرك") -> "BOUARG"
        preferredZone.contains("أطلايون") -> "ATAALAYOUN"
        preferredZone.contains("العروي") -> "AAROUIT_AIRPORT"
        preferredZone.contains("الكورنيش") && !preferredZone.contains("وسط المدينة") -> "CORNICHE"
        else -> "CENTRE"
    }
}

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
    val mapY: Float
)

object NadorLocations {
    val all: List<NadorLandmark> = listOf(
        NadorLandmark("CENTRE", "ساحة التحرير (وسط المدينة)", "وسط المدينة", "CITY", 0.44f, 0.46f),
        NadorLandmark("CORNICHE", "كورنيش الناظور (سيدي علي)", "الكورنيش", "CITY", 0.57f, 0.42f),
        NadorLandmark("OULED_MIMOUN", "سوق أولاد ميمون", "أولاد ميمون", "CITY", 0.36f, 0.42f),
        NadorLandmark("HAY_EL_MATAR", "حي المطار", "حي المطار", "CITY", 0.42f, 0.31f),
        NadorLandmark("GARE_ONCF", "محطة القطار (الناظور المدينة)", "محطة القطار", "CITY", 0.49f, 0.56f),
        NadorLandmark("GARE_ROUTIERE", "المحطة الطرقية", "المحطة الطرقية", "CITY", 0.34f, 0.56f),
        NadorLandmark("HOPITAL_HASSANI", "المستشفى الإقليمي الحسني", "المستشفى", "CITY", 0.39f, 0.64f),
        NadorLandmark("HAY_IDARI", "الحي الإداري", "الحي الإداري", "CITY", 0.48f, 0.38f),
        NadorLandmark("MARJANE", "مرجان الناظور", "مرجان", "CITY", 0.55f, 0.63f),
        NadorLandmark("BENI_ANSAR", "بني أنصار (الميناء)", "بني أنصار", "SUBURB", 0.46f, 0.14f),
        NadorLandmark("ATAALAYOUN", "أطلايون (مارتشيكا ميد)", "أطلايون", "SUBURB", 0.72f, 0.28f),
        NadorLandmark("ZEGHANGHANE", "أزغنغان", "أزغنغان", "SUBURB", 0.17f, 0.44f),
        NadorLandmark("BOUARG", "بوعرك", "بوعرك", "SUBURB", 0.68f, 0.72f),
        NadorLandmark("SELOUANE", "سلوان (الكلية)", "سلوان", "SUBURB", 0.42f, 0.80f),
        NadorLandmark("AAROUIT_AIRPORT", "مطار الناظور العروي", "مطار العروي", "SUBURB", 0.28f, 0.90f)
    )

    private val byKey: Map<String, NadorLandmark> = all.associateBy { it.key }

    fun find(key: String): NadorLandmark? = byKey[key]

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

    fun suggestedFareDh(distanceKm: Double, taxiType: TaxiType, passengers: Int): Int {
        return if (taxiType == TaxiType.PETIT) {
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
}

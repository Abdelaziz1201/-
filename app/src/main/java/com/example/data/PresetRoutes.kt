package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PresetTaxiRoute(
    val id: String,
    val fromKey: String,
    val toKey: String,
    val fromLabelAr: String,
    val toLabelAr: String,
    val fromLabelFr: String,
    val toLabelFr: String,
    val fromLabelEn: String,
    val toLabelEn: String,
    val defaultTaxiType: TaxiType
) {
    val estimatedDistanceKm: Double
        get() = NadorLocations.estimateDistanceKm(fromKey, toKey)

    fun suggestedFareDh(
        taxiType: TaxiType,
        passengers: Int,
        shareMode: TaxiShareMode = TaxiShareMode.SHARED
    ): Int =
        NadorLocations.suggestedFareDh(estimatedDistanceKm, taxiType, passengers, shareMode)

    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return fromLabelAr.lowercase().contains(q) ||
            toLabelAr.lowercase().contains(q) ||
            fromLabelFr.lowercase().contains(q) ||
            toLabelFr.lowercase().contains(q) ||
            fromLabelEn.lowercase().contains(q) ||
            toLabelEn.lowercase().contains(q)
    }
}

object NadorPresetRoutes {
    val all: List<PresetTaxiRoute> = listOf(
        PresetTaxiRoute(
            id = "nador_to_airport",
            fromKey = "CENTRE",
            toKey = "AAROUIT_AIRPORT",
            fromLabelAr = "الناظور",
            toLabelAr = "مطار العروي",
            fromLabelFr = "Nador",
            toLabelFr = "Aéroport El Aroui",
            fromLabelEn = "Nador",
            toLabelEn = "El Aroui Airport",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "airport_to_nador",
            fromKey = "AAROUIT_AIRPORT",
            toKey = "CENTRE",
            fromLabelAr = "مطار العروي",
            toLabelAr = "الناظور",
            fromLabelFr = "Aéroport El Aroui",
            toLabelFr = "Nador",
            fromLabelEn = "El Aroui Airport",
            toLabelEn = "Nador",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "centre_to_corniche",
            fromKey = "CENTRE",
            toKey = "CORNICHE",
            fromLabelAr = "ساحة التحرير",
            toLabelAr = "كورنيش الناظور",
            fromLabelFr = "Centre-ville",
            toLabelFr = "Corniche",
            fromLabelEn = "City Center",
            toLabelEn = "Corniche",
            defaultTaxiType = TaxiType.PETIT
        ),
        PresetTaxiRoute(
            id = "nador_to_beni_ansar",
            fromKey = "CENTRE",
            toKey = "BENI_ANSAR",
            fromLabelAr = "الناظور",
            toLabelAr = "بني أنصار (الميناء)",
            fromLabelFr = "Nador",
            toLabelFr = "Beni Ansar (Port)",
            fromLabelEn = "Nador",
            toLabelEn = "Beni Ansar (Port)",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "nador_to_selouane",
            fromKey = "CENTRE",
            toKey = "SELOUANE",
            fromLabelAr = "الناظور",
            toLabelAr = "سلوان (الكلية)",
            fromLabelFr = "Nador",
            toLabelFr = "Selouane (Faculté)",
            fromLabelEn = "Nador",
            toLabelEn = "Selouane (Campus)",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "nador_to_marjane",
            fromKey = "CENTRE",
            toKey = "MARJANE",
            fromLabelAr = "وسط المدينة",
            toLabelAr = "مرجان الناظور",
            fromLabelFr = "Centre-ville",
            toLabelFr = "Marjane Nador",
            fromLabelEn = "City Center",
            toLabelEn = "Marjane Nador",
            defaultTaxiType = TaxiType.PETIT
        ),
        PresetTaxiRoute(
            id = "nador_to_zeghanghane",
            fromKey = "CENTRE",
            toKey = "ZEGHANGHANE",
            fromLabelAr = "الناظور",
            toLabelAr = "أزغنغان",
            fromLabelFr = "Nador",
            toLabelFr = "Zeghanghane",
            fromLabelEn = "Nador",
            toLabelEn = "Zeghanghane",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "centre_to_gare_oncf",
            fromKey = "CENTRE",
            toKey = "GARE_ONCF",
            fromLabelAr = "ساحة التحرير",
            toLabelAr = "محطة القطار",
            fromLabelFr = "Place Tahrir",
            toLabelFr = "Gare ONCF",
            fromLabelEn = "Tahrir Square",
            toLabelEn = "Train Station",
            defaultTaxiType = TaxiType.PETIT
        ),
        PresetTaxiRoute(
            id = "nador_to_ataalayoun",
            fromKey = "CENTRE",
            toKey = "ATAALAYOUN",
            fromLabelAr = "الناظور",
            toLabelAr = "أطلايون (مارتشيكا)",
            fromLabelFr = "Nador",
            toLabelFr = "Atalayoun (Marchica)",
            fromLabelEn = "Nador",
            toLabelEn = "Atalayoun (Marchica)",
            defaultTaxiType = TaxiType.GRAND
        ),
        PresetTaxiRoute(
            id = "ouled_mimoun_to_hopital",
            fromKey = "OULED_MIMOUN",
            toKey = "HOPITAL_HASSANI",
            fromLabelAr = "أولاد ميمون",
            toLabelAr = "المستشفى الحسني",
            fromLabelFr = "Ouled Mimoun",
            toLabelFr = "Hôpital Hassani",
            fromLabelEn = "Ouled Mimoun",
            toLabelEn = "Hassani Hospital",
            defaultTaxiType = TaxiType.PETIT
        )
    )
}

object FavoriteRoutesManager {
    private const val PREFS_NAME = "taxi_nador_favorites"
    private const val KEY_IDS = "favorite_route_ids"

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): Set<String> {
        if (loaded) return _favoriteIds.value
        val saved = prefs(context).getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()
        _favoriteIds.value = saved
        loaded = true
        return saved
    }

    fun toggleFavorite(context: Context, routeId: String) {
        ensureLoaded(context)
        val current = _favoriteIds.value.toMutableSet()
        if (!current.add(routeId)) current.remove(routeId)
        prefs(context).edit().putStringSet(KEY_IDS, current).apply()
        _favoriteIds.value = current
    }
}

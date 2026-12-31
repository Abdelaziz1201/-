package com.example.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import com.example.audio.RideSoundEvent
import com.example.data.BroadcastAudience
import com.example.data.BroadcastType
import com.example.data.DriverApprovalStatus
import com.example.data.LostItemCategory
import com.example.data.LostItemStatus
import com.example.data.RideStatus
import com.example.data.TaxiType
import com.example.data.UserRole
import com.example.ui.TaxiFilter
import com.example.ui.TaxiTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val shortLabel: String,
    val isRtl: Boolean
) {
    AR(code = "ar", displayName = "العربية", shortLabel = "ع", isRtl = true),
    FR(code = "fr", displayName = "Français", shortLabel = "FR", isRtl = false),
    EN(code = "en", displayName = "English", shortLabel = "EN", isRtl = false);

    fun tr(ar: String, fr: String, en: String): String = when (this) {
        AR -> ar
        FR -> fr
        EN -> en
    }

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AR
    }
}

object AppLanguageManager {
    private const val PREFS_NAME = "taxi_nador_lang_prefs"
    private const val KEY_LANGUAGE = "selected_language"

    private val _language = MutableStateFlow(AppLanguage.AR)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): AppLanguage {
        if (loaded) return _language.value
        val saved = prefs(context).getString(KEY_LANGUAGE, null)
        val resolved = AppLanguage.fromCode(saved)
        _language.value = resolved
        loaded = true
        return resolved
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        prefs(context).edit().putString(KEY_LANGUAGE, language.code).apply()
        _language.value = language
        loaded = true
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.AR }

@Composable
@ReadOnlyComposable
fun tr(ar: String, fr: String, en: String): String =
    LocalAppLanguage.current.tr(ar, fr, en)

fun TaxiTab.localizedLabel(lang: AppLanguage): String = when (this) {
    TaxiTab.RADAR -> lang.tr("الطلبات", "Demandes", "Rides")
    TaxiTab.ACTIVE -> lang.tr("رحلتي", "Course", "My Ride")
    TaxiTab.LOST_FOUND -> lang.tr("الضائعات", "Objets", "Lost")
    TaxiTab.EARNINGS -> lang.tr("المداخيل", "Revenus", "Earnings")
    TaxiTab.ADMIN -> lang.tr("الإدارة", "Admin", "Admin")
    TaxiTab.PROFILE -> lang.tr("حسابي", "Profil", "Profile")
}

fun LostItemCategory.localizedLabel(lang: AppLanguage): String =
    lang.tr(labelAr, labelFr, labelEn)

fun LostItemStatus.localizedLabel(lang: AppLanguage): String =
    lang.tr(labelAr, labelFr, labelEn)

fun TaxiFilter.localizedLabel(lang: AppLanguage): String = when (this) {
    TaxiFilter.ALL -> lang.tr("الكل", "Tous", "All")
    TaxiFilter.PETIT -> lang.tr("طاكسي صغير", "Petit Taxi", "Petit Taxi")
    TaxiFilter.GRAND -> lang.tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
}

fun TaxiType.localizedLabel(lang: AppLanguage): String = when (this) {
    TaxiType.PETIT -> lang.tr("طاكسي صغير", "Petit Taxi", "Petit Taxi")
    TaxiType.GRAND -> lang.tr("طاكسي كبير", "Grand Taxi", "Grand Taxi")
}

fun UserRole.localizedLabel(lang: AppLanguage): String = when (this) {
    UserRole.DRIVER -> lang.tr("سائق", "Chauffeur", "Driver")
    UserRole.PASSENGER -> lang.tr("راكب", "Passager", "Passenger")
}

fun RideStatus.localizedLabel(lang: AppLanguage): String = when (this) {
    RideStatus.OPEN -> lang.tr("بانتظار سائق", "En attente", "Waiting")
    RideStatus.ACCEPTED -> lang.tr("تم القبول", "Acceptée", "Accepted")
    RideStatus.EN_ROUTE -> lang.tr("في الطريق", "En route", "On the way")
    RideStatus.ARRIVED -> lang.tr("وصل السائق", "Arrivé", "Arrived")
    RideStatus.IN_PROGRESS -> lang.tr("الرحلة جارية", "En cours", "In progress")
    RideStatus.COMPLETED -> lang.tr("مكتملة", "Terminée", "Completed")
    RideStatus.CANCELLED -> lang.tr("ملغاة", "Annulée", "Cancelled")
}

fun DriverApprovalStatus.localizedLabel(lang: AppLanguage): String = when (this) {
    DriverApprovalStatus.PENDING -> lang.tr("قيد المراجعة", "En révision", "Pending")
    DriverApprovalStatus.APPROVED -> lang.tr("معتمد", "Approuvé", "Approved")
    DriverApprovalStatus.REJECTED -> lang.tr("مرفوض", "Refusé", "Rejected")
}

fun BroadcastAudience.localizedLabel(lang: AppLanguage): String = when (this) {
    BroadcastAudience.ALL -> lang.tr("الجميع", "Tous", "Everyone")
    BroadcastAudience.DRIVERS -> lang.tr("السائقون فقط", "Chauffeurs", "Drivers only")
    BroadcastAudience.PASSENGERS -> lang.tr("الركاب فقط", "Passagers", "Passengers only")
}

fun BroadcastType.localizedLabel(lang: AppLanguage): String = when (this) {
    BroadcastType.UPDATE -> lang.tr("تحديث جديد", "Mise à jour", "New update")
    BroadcastType.INFO -> lang.tr("إعلان / معلومة", "Information", "Announcement")
    BroadcastType.URGENT -> lang.tr("تنبيه عاجل", "Alerte urgente", "Urgent alert")
}

fun RideSoundEvent.localizedLabel(lang: AppLanguage): String = when (this) {
    RideSoundEvent.ACCEPTED -> lang.tr("صوت قبول الطلب", "Son d'acceptation", "Accept sound")
    RideSoundEvent.ARRIVED -> lang.tr("صوت الوصول", "Son d'arrivée", "Arrival sound")
    RideSoundEvent.DEPARTURE -> lang.tr("صوت الإنطلاق", "Son de départ", "Departure sound")
    RideSoundEvent.NEW_MESSAGE -> lang.tr("صوت رسائل المحادثة", "Son des messages", "Chat message sound")
}

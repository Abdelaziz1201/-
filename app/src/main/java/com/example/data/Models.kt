package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaxiType(val labelAr: String, val shortLabelAr: String) {
    PETIT("طاكسي صغير", "صغير"),
    GRAND("طاكسي كبير", "كبير");

    companion object {
        fun safeValueOf(raw: String?): TaxiType =
            entries.firstOrNull { it.name == raw } ?: PETIT
    }
}

enum class TaxiShareMode(val labelAr: String, val labelFr: String, val labelEn: String) {
    SHARED("مشاركة الطاكسي", "Taxi Partagé", "Shared Taxi"),
    PRIVATE("طاكسي خاص", "Taxi Privatisé", "Private Taxi");

    companion object {
        fun safeValueOf(raw: String?): TaxiShareMode =
            entries.firstOrNull { it.name == raw } ?: SHARED
    }
}

enum class UserRole(val labelAr: String) {
    DRIVER("سائق"),
    PASSENGER("راكب");

    companion object {
        fun safeValueOf(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: DRIVER
    }
}

enum class RideStatus(val labelAr: String) {
    OPEN("مفتوح للعروض"),
    ACCEPTED("تم القبول"),
    EN_ROUTE("في الطريق للراكب"),
    ARRIVED("وصل السائق"),
    IN_PROGRESS("الرحلة جارية"),
    COMPLETED("مكتملة"),
    CANCELLED("ملغاة");

    val isActive: Boolean
        get() = this == ACCEPTED || this == EN_ROUTE || this == ARRIVED || this == IN_PROGRESS

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED

    companion object {
        fun safeValueOf(raw: String?): RideStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class BidStatus(val labelAr: String) {
    PENDING("بانتظار رد الراكب"),
    ACCEPTED("مقبول"),
    REJECTED("مرفوض"),
    WITHDRAWN("مسحوب");

    companion object {
        fun safeValueOf(raw: String?): BidStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class DriverApprovalStatus(val labelAr: String) {
    PENDING("قيد مراجعة الإدارة"),
    APPROVED("معتمد ونشط"),
    REJECTED("مرفوض — يحتاج تعديل");

    companion object {
        fun safeValueOf(raw: String?): DriverApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class DriverDocType(
    val key: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String,
    val hintAr: String,
    val hintFr: String,
    val hintEn: String
) {
    CIN_FRONT(
        key = "cinFront",
        labelAr = "بطاقة التعريف الوطنية (الأمام)",
        labelFr = "CIN (Recto)",
        labelEn = "National ID (Front)",
        hintAr = "صورة واضحة للواجهة الأمامية لبطاقة التعريف",
        hintFr = "Photo claire du recto de la CIN",
        hintEn = "Clear photo of the front of your ID card"
    ),
    CIN_BACK(
        key = "cinBack",
        labelAr = "بطاقة التعريف الوطنية (الخلف)",
        labelFr = "CIN (Verso)",
        labelEn = "National ID (Back)",
        hintAr = "صورة واضحة للواجهة الخلفية لبطاقة التعريف",
        hintFr = "Photo claire du verso de la CIN",
        hintEn = "Clear photo of the back of your ID card"
    ),
    TRUST_LICENSE(
        key = "trustLicense",
        labelAr = "رخصة الثقة (الأمام)",
        labelFr = "Permis de confiance (Recto)",
        labelEn = "Trust License (Front)",
        hintAr = "صورة واضحة للواجهة الأمامية لرخصة الثقة",
        hintFr = "Photo claire du recto du permis de confiance",
        hintEn = "Clear photo of the front of your trust license"
    ),
    TAXI_PHOTO(
        key = "taxiPhoto",
        labelAr = "صورة سيارة الأجرة (تبين رقم المأذونية)",
        labelFr = "Photo du taxi (avec n° d'agrément)",
        labelEn = "Taxi Photo (showing permit no.)",
        hintAr = "صورة واضحة لسيارة الأجرة من الخارج تُظهر رقم المأذونية بوضوح",
        hintFr = "Photo claire de l'extérieur du taxi montrant le n° d'agrément",
        hintEn = "Clear exterior photo of your taxi showing the permit number"
    );

    companion object {
        fun fromKey(key: String): DriverDocType? = entries.firstOrNull { it.key == key }
    }
}

object AdminConfig {
    const val ADMIN_EMAIL = "abdelazizsekali93@gmail.com"

    fun isAdmin(email: String, isEmailVerified: Boolean): Boolean =
        isEmailVerified && email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.DRIVER.name,
    val taxiType: String = TaxiType.PETIT.name,
    val taxiNumber: String = "",
    val licenseNumber: String = "",
    val vehicleModel: String = "",
    val preferredZone: String = "وسط المدينة والكورنيش",
    val online: Boolean = true,
    val avatarBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateUserInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phone: String = "",
    val email: String = "",
    val phoneConfirmed: Boolean = false,
    @ServerTimestamp val phoneConfirmedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RegisteredPassengerItem(
    val userId: String,
    val profile: UserProfile,
    val privateInfo: PrivateUserInfo? = null
)

@Keep
@IgnoreExtraProperties
data class ManualTrip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pickup: String = "",
    val dropoff: String = "",
    val fareDh: Long = 0L,
    val taxiType: String = TaxiType.PETIT.name,
    val passengersCount: Long = 1L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideRequest(
    @DocumentId val id: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val pickupArea: String = "",
    val dropoffArea: String = "",
    val pickupKey: String = "CENTRE",
    val dropoffKey: String = "CORNICHE",
    val taxiType: String = TaxiType.PETIT.name,
    val shareMode: String = TaxiShareMode.SHARED.name,
    val passengersCount: Long = 1L,
    val offeredFareDh: Long = 15L,
    val distanceKm: Double = 2.0,
    val note: String = "",
    val status: String = RideStatus.OPEN.name,
    val assignedDriverId: String = "",
    val assignedDriverName: String = "",
    val assignedTaxiNumber: String = "",
    val agreedFareDh: Long = 0L,
    val pickupLat: Double? = null,
    val pickupLng: Double? = null,
    val dropoffLat: Double? = null,
    val dropoffLng: Double? = null,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val cancelledByRole: String = "",
    val cancelledById: String = "",
    val cancelledByName: String = "",
    val cancellationReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideBid(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val taxiType: String = TaxiType.PETIT.name,
    val taxiNumber: String = "",
    val vehicleModel: String = "",
    val bidFareDh: Long = 15L,
    val etaMinutes: Long = 4L,
    val status: String = BidStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineDriver(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val displayName: String = "",
    val taxiType: String = TaxiType.PETIT.name,
    val taxiNumber: String = "",
    val vehicleModel: String = "",
    val preferredZone: String = "وسط المدينة والكورنيش",
    val zoneKey: String = "CENTRE",
    val online: Boolean = true,
    val lat: Double? = null,
    val lng: Double? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverApplication(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val displayName: String = "",
    val phone: String = "",
    val email: String = "",
    val taxiType: String = TaxiType.PETIT.name,
    val taxiNumber: String = "",
    val agrementNumber: String = "",
    val trustLicenseExpiry: String = "",
    val insuranceExpiry: String = "",
    val vehicleModel: String = "",
    val preferredZone: String = "وسط المدينة والكورنيش",
    val status: String = DriverApprovalStatus.PENDING.name,
    val adminNote: String = "",
    val hasCinFront: Boolean = false,
    val hasCinBack: Boolean = false,
    val hasTrustLicense: Boolean = false,
    val hasTaxiPhoto: Boolean = false,
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverDocImage(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val docType: String = "",
    val imageBase64: String = "",
    val mimeType: String = "image/jpeg",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class EarningsEntry(
    val id: String,
    val pickup: String,
    val dropoff: String,
    val fareDh: Long,
    val taxiType: TaxiType,
    val sourceLabel: String, // "تطبيق" or "شارع"
    val timestampMillis: Long
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.PASSENGER.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class BroadcastAudience(val labelAr: String) {
    ALL("الجميع"),
    DRIVERS("السائقون فقط"),
    PASSENGERS("الركاب فقط");

    companion object {
        fun safeValueOf(raw: String?): BroadcastAudience =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class BroadcastType(val labelAr: String) {
    UPDATE("تحديث جديد"),
    INFO("إعلان / معلومة"),
    URGENT("تنبيه عاجل");

    companion object {
        fun safeValueOf(raw: String?): BroadcastType =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class AppReleaseConfig(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "",
    val title: String = "",
    val releaseNotes: String = "",
    val updateUrl: String = "",
    val forceUpdate: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminBroadcast(
    @DocumentId val id: String = "",
    val broadcastId: String = "",
    val title: String = "",
    val message: String = "",
    val targetAudience: String = BroadcastAudience.ALL.name,
    val broadcastType: String = BroadcastType.UPDATE.name,
    val actionUrl: String = "",
    val actionLabel: String = "",
    val active: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val RIDE_REQUEST_TTL_MS: Long = 5 * 60 * 1000L // 5 minutes maximum active OPEN ride duration

object MoroccanPhoneHelper {
    private val moroccanRegex = Regex("^(\\+212|0)(5|6|7)\\d{8}$")

    fun normalize(raw: String): String {
        val cleaned = raw.trim().replace(" ", "").replace("-", "").replace(".", "")
        return when {
            cleaned.startsWith("00212") -> "+212" + cleaned.removePrefix("00212")
            cleaned.startsWith("212") && cleaned.length == 12 -> "+$cleaned"
            else -> cleaned
        }
    }

    fun isValid(raw: String): Boolean {
        val norm = normalize(raw)
        return norm.isNotEmpty() && moroccanRegex.matches(norm)
    }

    fun toE164(raw: String): String {
        val norm = normalize(raw)
        return when {
            norm.startsWith("0") && norm.length == 10 -> "+212" + norm.drop(1)
            norm.startsWith("+") -> norm
            norm.startsWith("00") -> "+" + norm.drop(2)
            else -> norm
        }
    }

    fun isValidE164(raw: String): Boolean {
        val e164 = toE164(raw)
        return Regex("^\\+[1-9]\\d{7,14}$").matches(e164)
    }

    fun toDialUri(raw: String): String {
        val norm = normalize(raw)
        return "tel:$norm"
    }
}

@Keep
@IgnoreExtraProperties
data class RideRating(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class LostItemCategory(val labelAr: String, val labelFr: String, val labelEn: String) {
    PHONE("هاتف", "Téléphone", "Phone"),
    WALLET("محفظة / نقود", "Portefeuille", "Wallet"),
    BAG("حقيبة", "Sac", "Bag"),
    KEYS("مفاتيح", "Clés", "Keys"),
    DOCUMENTS("وثائق", "Documents", "Documents"),
    OTHER("أغراض أخرى", "Autre", "Other");

    companion object {
        fun safeValueOf(raw: String?): LostItemCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class LostItemStatus(val labelAr: String, val labelFr: String, val labelEn: String) {
    OPEN("مفتوح", "Ouvert", "Open"),
    FOUND("تم العثور", "Retrouvé", "Found"),
    CLOSED("مغلق", "Fermé", "Closed");

    companion object {
        fun safeValueOf(raw: String?): LostItemStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class LostItemReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val reporterRole: String = UserRole.PASSENGER.name,
    val title: String = "",
    val category: String = LostItemCategory.OTHER.name,
    val description: String = "",
    val area: String = "",
    val rideDateLabel: String = "",
    val contactHint: String = "",
    val status: String = LostItemStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LostItemChatThread(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val reporterId: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val participantRole: String = UserRole.PASSENGER.name,
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LostItemChatMessage(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val threadId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.PASSENGER.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideContactInfo(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val passengerPhone: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val SOS_ALERT_TTL_MS: Long = 60 * 60 * 1000L // 60 minutes maximum active SOS visibility

enum class SosStatus(val labelAr: String) {
    ACTIVE("نشط — يحتاج مساعدة"),
    RESOLVED("تم الحل — السائق بأمان");

    companion object {
        fun safeValueOf(raw: String?): SosStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class SosAlert(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val taxiType: String = TaxiType.PETIT.name,
    val taxiNumber: String = "",
    val vehicleModel: String = "",
    val area: String = "",
    val note: String = "",
    val rideId: String = "",
    val lat: Double = 35.1681,
    val lng: Double = -2.9335,
    val status: String = SosStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

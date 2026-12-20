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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
    val passengersCount: Long = 1L,
    val offeredFareDh: Long = 15L,
    val distanceKm: Double = 2.0,
    val note: String = "",
    val status: String = RideStatus.OPEN.name,
    val assignedDriverId: String = "",
    val assignedDriverName: String = "",
    val assignedTaxiNumber: String = "",
    val agreedFareDh: Long = 0L,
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

data class EarningsEntry(
    val id: String,
    val pickup: String,
    val dropoff: String,
    val fareDh: Long,
    val taxiType: TaxiType,
    val sourceLabel: String, // "تطبيق" or "شارع"
    val timestampMillis: Long
)

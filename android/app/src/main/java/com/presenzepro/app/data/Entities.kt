package com.presenzepro.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.StaffRole
import java.util.UUID

internal fun newId(): String = UUID.randomUUID().toString()

/**
 * Entità Room: rispecchiano i modelli SwiftData dell'app iOS.
 * Le relazioni sono espresse tramite id (String) per semplicità e per rendere
 * backup/ripristino e test completamente prevedibili.
 */

@Entity(tableName = "locations")
data class LocationEntity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val address: String = "",
    val city: String = "",
    val postalCode: String = "",
    val phone: String = "",
    val email: String = "",
    val colorHex: String = "#0E7C6B",
    val openingHours: String = "Lun-Ven 07:00-22:00",
    val singleEntryPrice: Double = 10.0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val capacity: Int = 12,
    val locationId: String? = null
)

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey val id: String = newId(),
    val firstName: String,
    val lastName: String,
    val phone: String = "",
    val email: String = "",
    val birthDate: Long? = null,
    val taxCode: String = "",
    val cardCode: String = "",
    val photoData: ByteArray? = null,
    val isActive: Boolean = true,
    val allowedLocationIDs: List<String> = emptyList(),
    val gdprConsent: Boolean = false,
    val marketingConsent: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemberEntity) return false
        return id == other.id && firstName == other.firstName && lastName == other.lastName &&
            phone == other.phone && email == other.email && birthDate == other.birthDate &&
            taxCode == other.taxCode && cardCode == other.cardCode &&
            photoData.contentEquals(other.photoData) && isActive == other.isActive &&
            allowedLocationIDs == other.allowedLocationIDs && gdprConsent == other.gdprConsent &&
            marketingConsent == other.marketingConsent && notes == other.notes && createdAt == other.createdAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + firstName.hashCode()
        result = 31 * result + lastName.hashCode()
        result = 31 * result + phone.hashCode()
        result = 31 * result + email.hashCode()
        result = 31 * result + (birthDate?.hashCode() ?: 0)
        result = 31 * result + taxCode.hashCode()
        result = 31 * result + cardCode.hashCode()
        result = 31 * result + (photoData?.contentHashCode() ?: 0)
        result = 31 * result + isActive.hashCode()
        result = 31 * result + allowedLocationIDs.hashCode()
        result = 31 * result + gdprConsent.hashCode()
        result = 31 * result + marketingConsent.hashCode()
        result = 31 * result + notes.hashCode()
        result = 31 * result + createdAt.hashCode()
        return result
    }
}

@Entity(tableName = "plans")
data class MembershipPlanEntity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val type: PlanType,
    val price: Double,
    val credits: Int = 0,
    val durationDays: Int = 30,
    val validityDays: Int = 0,
    val graceDays: Int = 0,
    val maxFreezes: Int = 1,
    val allowedLocationIDs: List<String> = emptyList(),
    val colorHex: String = "#0E7C6B",
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memberships")
data class MembershipEntity(
    @PrimaryKey val id: String = newId(),
    val memberId: String? = null,
    val planId: String? = null,
    val startDate: Long,
    val endDate: Long? = null,
    val creditsRemaining: Int = 0,
    val pricePaid: Double = 0.0,
    val purchasedAtLocationId: String? = null,
    val isSuspended: Boolean = false,
    val suspendedAt: Long? = null,
    val freezeCount: Int = 0,
    val isCancelled: Boolean = false,
    val graceDays: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "checkins")
data class CheckInEntity(
    @PrimaryKey val id: String = newId(),
    val date: Long = System.currentTimeMillis(),
    val kind: CheckInKind = CheckInKind.membership,
    val memberId: String? = null,
    val membershipId: String? = null,
    val locationId: String? = null,
    val amountPaid: Double = 0.0,
    val operatorName: String = "",
    val note: String = "",
    val courseSessionId: String? = null
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String = newId(),
    val date: Long = System.currentTimeMillis(),
    val amount: Double = 0.0,
    val method: PaymentMethod = PaymentMethod.cash,
    val memberId: String? = null,
    val membershipId: String? = null,
    val locationId: String? = null,
    val receiptNumber: String = "",
    val kind: String = "membership",
    val note: String = ""
)

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val details: String = "",
    val colorHex: String = "#2563EB",
    val locationId: String? = null,
    val roomId: String? = null,
    val instructorId: String? = null,
    val capacity: Int = 12,
    val durationMinutes: Int = 60,
    val weekday: Int = 2,
    val startHour: Int = 18,
    val startMinute: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sessions")
data class CourseSessionEntity(
    @PrimaryKey val id: String = newId(),
    val startDate: Long,
    val endDate: Long,
    val courseId: String? = null,
    val roomId: String? = null,
    val instructorId: String? = null,
    val capacityOverride: Int? = null,
    val isCancelled: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "bookings")
data class BookingEntity(
    @PrimaryKey val id: String = newId(),
    val createdAt: Long = System.currentTimeMillis(),
    val status: BookingStatus = BookingStatus.confirmed,
    val sessionId: String? = null,
    val memberId: String? = null,
    val note: String = ""
)

@Entity(tableName = "instructors")
data class InstructorEntity(
    @PrimaryKey val id: String = newId(),
    val firstName: String,
    val lastName: String,
    val phone: String = "",
    val email: String = "",
    val colorHex: String = "#2563EB",
    val locationIDs: List<String> = emptyList(),
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "staff")
data class StaffUserEntity(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val role: StaffRole = StaffRole.receptionist,
    val locationId: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audits")
data class AuditLogEntity(
    @PrimaryKey val id: String = newId(),
    val date: Long = System.currentTimeMillis(),
    val actor: String = "",
    val action: String = "",
    val details: String = ""
)

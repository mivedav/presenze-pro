package com.presenzepro.pc.core

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale
import java.util.UUID

const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

fun newId(): String = UUID.randomUUID().toString()

fun now(): Long = System.currentTimeMillis()

fun Long.startOfDay(): Long {
    val date = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

fun Long.addDaysKeepingTime(days: Int): Long =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).plusDays(days.toLong()).toInstant().toEpochMilli()

fun Long.addDays(days: Int): Long =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
        .plusDays(days.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun Long.withTime(hour: Int, minute: Int): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}

fun Long.daysBetween(other: Long): Int {
    val zone = ZoneId.systemDefault()
    val from = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    val to = Instant.ofEpochMilli(other).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(from, to).toInt()
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.toEpochMillis(): Long =
    atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun Long.sameDay(other: Long): Boolean =
    Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate() ==
        Instant.ofEpochMilli(other).atZone(ZoneId.systemDefault()).toLocalDate()

fun Long.startOfWeek(): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
    val diff = (date.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    return date.minusDays(diff.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
}

object Fmt {
    private val locale = Locale.ITALY
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
    private val shortTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", locale)
    private val weekdayFormatter = DateTimeFormatter.ofPattern("EEE", locale)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val longDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale)

    fun euro(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.currency = Currency.getInstance("EUR")
        formatter.maximumFractionDigits = 2
        formatter.minimumFractionDigits = 2
        return formatter.format(amount)
    }

    fun shortDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(shortDateFormatter)

    fun shortTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(shortTimeFormatter)

    fun dayMonth(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(dayMonthFormatter)

    fun weekdayShort(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(weekdayFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    fun monthYear(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(monthYearFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    fun longDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().format(longDateFormatter)
            .replaceFirstChar { it.titlecase(locale) }

    fun weekdayName(weekday: Int): String = when (weekday) {
        1 -> "Domenica"; 2 -> "Lunedì"; 3 -> "Martedì"; 4 -> "Mercoledì"
        5 -> "Giovedì"; 6 -> "Venerdì"; 7 -> "Sabato"; else -> "—"
    }

    fun weekdayShortName(weekday: Int): String = when (weekday) {
        1 -> "Dom"; 2 -> "Lun"; 3 -> "Mar"; 4 -> "Mer"; 5 -> "Gio"; 6 -> "Ven"; 7 -> "Sab"; else -> "—"
    }
}

fun Double.euro(): String = Fmt.euro(this)
fun weekdayName(weekday: Int): String = Fmt.weekdayName(weekday)
fun weekdayShortName(weekday: Int): String = Fmt.weekdayShortName(weekday)
fun Long.shortDate(): String = Fmt.shortDate(this)
fun Long.shortTime(): String = Fmt.shortTime(this)
fun Long.dayMonth(): String = Fmt.dayMonth(this)
fun Long.weekdayShort(): String = Fmt.weekdayShort(this)
fun Long.monthYear(): String = Fmt.monthYear(this)
fun Long.longDate(): String = Fmt.longDate(this)

// --------------------------------------------------------------------- enums

enum class PlanType(val title: String) {
    credits("A ingressi"), time("A tempo");
}

enum class MembershipStatus(val title: String) {
    active("Attivo"), expiring("In scadenza"), expired("Scaduto"),
    exhausted("Esaurito"), suspended("Sospeso"), cancelled("Annullato")
}

enum class PaymentMethod(val title: String) {
    cash("Contanti"), card("Carta"), bankTransfer("Bonifico"), other("Altro")
}

enum class CheckInKind(val title: String) {
    membership("Abbonamento"), singleEntry("Ingresso singolo"), course("Corso")
}

enum class BookingStatus(val title: String) {
    confirmed("Confermata"), waitlist("Lista d'attesa"), attended("Presente"),
    cancelled("Annullata"), noShow("Assente");

    val isActive: Boolean get() = this == confirmed || this == waitlist || this == attended
}

enum class StaffRole(val title: String) {
    owner("Titolare"), receptionist("Reception"), instructor("Istruttore")
}

object AuditActions {
    const val CHECK_IN = "Ingresso"
    const val SINGLE_ENTRY = "Ingresso singolo"
    const val NEW_MEMBERSHIP = "Nuovo abbonamento"
    const val FREEZE = "Sospensione abbonamento"
    const val UNFREEZE = "Riattivazione abbonamento"
    const val CANCEL_MEMBERSHIP = "Annullamento abbonamento"
    const val DEMO_DATA = "Dati demo"
    const val BACKUP_IMPORT = "Ripristino backup"
    const val BACKUP_EXPORT = "Esportazione backup"
    const val CLEAR_DATA = "Azzeramento dati"
}

// ------------------------------------------------------------------ entities

data class AppSettings(
    val businessName: String = "",
    val operatorName: String = "Titolare",
    val leadDays: Int = 7,
    val lowCreditThreshold: Int = 2,
    val blockDuplicateCheckIn: Boolean = true,
    val selectedLocationId: String? = null
)

data class Location(
    val id: String = newId(),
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
    val createdAt: Long = now()
) {
    val fullAddress: String
        get() = listOf(address, postalCode, city).map { it.trim() }
            .filter { it.isNotEmpty() }.joinToString(", ")
}

data class Room(
    val id: String = newId(),
    val name: String,
    val capacity: Int = 12,
    val locationId: String? = null
)

data class Member(
    val id: String = newId(),
    val firstName: String,
    val lastName: String,
    val phone: String = "",
    val email: String = "",
    val birthDate: Long? = null,
    val taxCode: String = "",
    val cardCode: String = "",
    val photoDataBase64: String? = null,
    val isActive: Boolean = true,
    val allowedLocationIDs: List<String> = emptyList(),
    val gdprConsent: Boolean = false,
    val marketingConsent: Boolean = false,
    val notes: String = "",
    val createdAt: Long = now()
) {
    val fullName: String get() = "$firstName $lastName".trim()
    val initials: String
        get() = listOf(firstName, lastName).filter { it.isNotEmpty() }
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifEmpty { "?" }

    fun canAccess(locationId: String): Boolean =
        allowedLocationIDs.isEmpty() || allowedLocationIDs.contains(locationId)
}

data class MembershipPlan(
    val id: String = newId(),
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
    val createdAt: Long = now()
) {
    val typeDescription: String
        get() = when (type) {
            PlanType.credits -> {
                val validity = if (validityDays > 0) "valido $validityDays giorni" else "senza scadenza"
                "$credits ingressi • $validity"
            }
            PlanType.time -> "$durationDays giorni • ingressi illimitati"
        }

    fun isValidFor(locationId: String): Boolean =
        allowedLocationIDs.isEmpty() || allowedLocationIDs.contains(locationId)
}

data class Membership(
    val id: String = newId(),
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
    val createdAt: Long = now()
)

data class CheckIn(
    val id: String = newId(),
    val date: Long = now(),
    val kind: CheckInKind = CheckInKind.membership,
    val memberId: String? = null,
    val membershipId: String? = null,
    val locationId: String? = null,
    val amountPaid: Double = 0.0,
    val operatorName: String = "",
    val note: String = "",
    val courseSessionId: String? = null
)

data class Payment(
    val id: String = newId(),
    val date: Long = now(),
    val amount: Double = 0.0,
    val method: PaymentMethod = PaymentMethod.cash,
    val memberId: String? = null,
    val membershipId: String? = null,
    val locationId: String? = null,
    val receiptNumber: String = "",
    val kind: String = "membership",
    val note: String = ""
) {
    val kindDescription: String
        get() = when (kind) {
            "membership" -> "Abbonamento"
            "singleEntry" -> "Ingresso singolo"
            else -> "Altro"
        }
}

data class Course(
    val id: String = newId(),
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
    val createdAt: Long = now()
) {
    val scheduleDescription: String
        get() = "${weekdayName(weekday)} • ${String.format("%02d:%02d", startHour, startMinute)}"
}

data class CourseSession(
    val id: String = newId(),
    val startDate: Long,
    val endDate: Long,
    val courseId: String? = null,
    val roomId: String? = null,
    val instructorId: String? = null,
    val capacityOverride: Int? = null,
    val isCancelled: Boolean = false,
    val notes: String = ""
) {
    val timeRange: String get() = "${startDate.shortTime()}–${endDate.shortTime()}"
}

data class Booking(
    val id: String = newId(),
    val createdAt: Long = now(),
    val status: BookingStatus = BookingStatus.confirmed,
    val sessionId: String? = null,
    val memberId: String? = null,
    val note: String = ""
)

data class Instructor(
    val id: String = newId(),
    val firstName: String,
    val lastName: String,
    val phone: String = "",
    val email: String = "",
    val colorHex: String = "#2563EB",
    val locationIDs: List<String> = emptyList(),
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAt: Long = now()
) {
    val fullName: String get() = "$firstName $lastName".trim()
}

data class StaffUser(
    val id: String = newId(),
    val name: String,
    val role: StaffRole = StaffRole.receptionist,
    val locationId: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = now()
)

data class AuditLog(
    val id: String = newId(),
    val date: Long = now(),
    val actor: String = "",
    val action: String = "",
    val details: String = ""
)

data class StoreData(
    val settings: AppSettings = AppSettings(),
    val locations: List<Location> = emptyList(),
    val rooms: List<Room> = emptyList(),
    val members: List<Member> = emptyList(),
    val plans: List<MembershipPlan> = emptyList(),
    val memberships: List<Membership> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val courses: List<Course> = emptyList(),
    val sessions: List<CourseSession> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val instructors: List<Instructor> = emptyList(),
    val staff: List<StaffUser> = emptyList(),
    val audits: List<AuditLog> = emptyList()
) {
    val isEmpty: Boolean
        get() = locations.isEmpty() && members.isEmpty() && plans.isEmpty() && memberships.isEmpty() &&
            checkIns.isEmpty() && payments.isEmpty() && courses.isEmpty() && sessions.isEmpty() &&
            bookings.isEmpty() && instructors.isEmpty() && staff.isEmpty() && rooms.isEmpty()

    fun location(id: String?): Location? = locations.firstOrNull { it.id == id }
    fun room(id: String?): Room? = rooms.firstOrNull { it.id == id }
    fun member(id: String?): Member? = members.firstOrNull { it.id == id }
    fun plan(id: String?): MembershipPlan? = plans.firstOrNull { it.id == id }
    fun membership(id: String?): Membership? = memberships.firstOrNull { it.id == id }
    fun course(id: String?): Course? = courses.firstOrNull { it.id == id }
    fun session(id: String?): CourseSession? = sessions.firstOrNull { it.id == id }
    fun instructor(id: String?): Instructor? = instructors.firstOrNull { it.id == id }
}

// ------------------------------------------------------- domain extensions

fun Membership.status(plan: MembershipPlan?, at: Long = now()): MembershipStatus {
    if (isCancelled) return MembershipStatus.cancelled
    if (isSuspended) return MembershipStatus.suspended
    if (endDate != null) {
        val graceEnd = endDate + graceDays.toLong() * DAY_MILLIS
        if (graceEnd < at) return MembershipStatus.expired
    }
    if (plan?.type == PlanType.credits && creditsRemaining <= 0) return MembershipStatus.exhausted
    val remaining = daysRemaining(at)
    if (remaining != null && remaining <= 7) return MembershipStatus.expiring
    return MembershipStatus.active
}

fun Membership.isUsable(plan: MembershipPlan?, at: Long = now()): Boolean {
    val s = status(plan, at)
    return s == MembershipStatus.active || s == MembershipStatus.expiring
}

fun Membership.daysRemaining(at: Long = now()): Int? {
    val end = endDate ?: return null
    return at.startOfDay().daysBetween(end.startOfDay())
}

fun Membership.expiryDescription(at: Long = now()): String {
    val end = endDate ?: return "Nessuna scadenza"
    val remaining = daysRemaining(at) ?: return end.shortDate()
    return when {
        remaining < 0 -> "Scaduto il ${end.shortDate()}"
        remaining == 0 -> "Scade oggi"
        remaining == 1 -> "Scade domani"
        else -> "Scade tra $remaining giorni"
    }
}

fun Membership.isValidFor(plan: MembershipPlan?, locationId: String): Boolean =
    plan?.isValidFor(locationId) ?: true

fun Membership.canFreeze(plan: MembershipPlan?): Boolean =
    !isSuspended && !isCancelled && freezeCount < (plan?.maxFreezes ?: 0)

fun CourseSession.effectiveCapacity(course: Course?, room: Room?): Int =
    capacityOverride ?: course?.capacity ?: room?.capacity ?: 0

fun CourseSession.confirmedBookings(all: List<Booking>): List<Booking> =
    all.filter { it.sessionId == id && (it.status == BookingStatus.confirmed || it.status == BookingStatus.attended) }

fun CourseSession.waitlistBookings(all: List<Booking>): List<Booking> =
    all.filter { it.sessionId == id && it.status == BookingStatus.waitlist }.sortedBy { it.createdAt }

fun CourseSession.isFull(course: Course?, room: Room?, all: List<Booking>): Boolean =
    confirmedBookings(all).size >= effectiveCapacity(course, room)

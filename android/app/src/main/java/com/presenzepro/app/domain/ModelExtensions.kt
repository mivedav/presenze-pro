package com.presenzepro.app.domain

import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.daysBetween
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.weekdayName
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.data.RoomEntity

// ------------------------------------------------------------------ Location
val LocationEntity.fullAddress: String
    get() = listOf(address, postalCode, city)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(", ")

// -------------------------------------------------------------------- Member
val MemberEntity.fullName: String
    get() = "$firstName $lastName".trim()

val MemberEntity.initials: String
    get() {
        val letters = listOf(firstName, lastName)
            .filter { it.isNotEmpty() }
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
        return letters.ifEmpty { "?" }
    }

fun MemberEntity.canAccess(locationId: String): Boolean =
    allowedLocationIDs.isEmpty() || allowedLocationIDs.contains(locationId)

// ------------------------------------------------------------ MembershipPlan
val MembershipPlanEntity.typeDescription: String
    get() = when (type) {
        PlanType.credits -> {
            val validity = if (validityDays > 0) "valido $validityDays giorni" else "senza scadenza"
            "$credits ingressi · $validity"
        }
        PlanType.time -> "$durationDays giorni · ingressi illimitati"
    }

fun MembershipPlanEntity.isValidFor(locationId: String): Boolean =
    allowedLocationIDs.isEmpty() || allowedLocationIDs.contains(locationId)

// ---------------------------------------------------------------- Membership
fun MembershipEntity.status(plan: MembershipPlanEntity?, at: Long = now()): MembershipStatus {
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

fun MembershipEntity.isUsable(plan: MembershipPlanEntity?, at: Long = now()): Boolean {
    val s = status(plan, at)
    return s == MembershipStatus.active || s == MembershipStatus.expiring
}

fun MembershipEntity.daysRemaining(at: Long = now()): Int? {
    val end = endDate ?: return null
    return at.startOfDay().daysBetween(end.startOfDay())
}

fun MembershipEntity.expiryDescription(at: Long = now()): String {
    val end = endDate ?: return "Nessuna scadenza"
    val remaining = daysRemaining(at) ?: return end.shortDate()
    return when {
        remaining < 0 -> "Scaduto il ${end.shortDate()}"
        remaining == 0 -> "Scade oggi"
        remaining == 1 -> "Scade domani"
        else -> "Scade tra $remaining giorni"
    }
}

fun MembershipEntity.planName(plan: MembershipPlanEntity?): String = plan?.name ?: "Abbonamento"

fun MembershipEntity.creditsDescription(plan: MembershipPlanEntity?): String {
    if (plan == null) return "—"
    if (plan.type == PlanType.time) return "Ingressi illimitati"
    return "$creditsRemaining ingressi residui"
}

fun MembershipEntity.isTimeBased(plan: MembershipPlanEntity?): Boolean = plan?.type == PlanType.time

fun MembershipEntity.isValidFor(plan: MembershipPlanEntity?, locationId: String): Boolean =
    plan?.isValidFor(locationId) ?: true

fun MembershipEntity.canFreeze(plan: MembershipPlanEntity?): Boolean =
    !isSuspended && !isCancelled && freezeCount < (plan?.maxFreezes ?: 0)

// ------------------------------------------------------------------- CheckIn
fun CheckInEntity.displayName(member: MemberEntity?): String {
    if (member != null) return member.fullName
    return note.ifEmpty { "Ospite" }
}

// ------------------------------------------------------------------- Payment
val PaymentEntity.kindDescription: String
    get() = when (kind) {
        "membership" -> "Abbonamento"
        "singleEntry" -> "Ingresso singolo"
        else -> "Altro"
    }

// ----------------------------------------------------------------- Instructor
val InstructorEntity.fullName: String
    get() = "$firstName $lastName".trim()

val InstructorEntity.initials: String
    get() {
        val letters = listOf(firstName, lastName)
            .filter { it.isNotEmpty() }
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
        return letters.ifEmpty { "?" }
    }

// --------------------------------------------------------------------- Course
fun CourseEntity.scheduleDescription(): String =
    "${weekdayName(weekday)} · ${String.format("%02d:%02d", startHour, startMinute)}"

// ------------------------------------------------------------ CourseSession
fun CourseSessionEntity.title(course: CourseEntity?): String = course?.name ?: "Corso"

fun CourseSessionEntity.effectiveCapacity(
    course: CourseEntity?,
    room: RoomEntity?,
    sessionBookings: List<BookingEntity> = emptyList()
): Int = capacityOverride ?: course?.capacity ?: room?.capacity ?: 0

fun CourseSessionEntity.confirmedBookings(allBookings: List<BookingEntity>): List<BookingEntity> =
    allBookings.filter { it.sessionId == id && (it.status == BookingStatus.confirmed || it.status == BookingStatus.attended) }

fun CourseSessionEntity.waitlistBookings(allBookings: List<BookingEntity>): List<BookingEntity> =
    allBookings.filter { it.sessionId == id && it.status == BookingStatus.waitlist }
        .sortedBy { it.createdAt }

fun CourseSessionEntity.activeBookings(allBookings: List<BookingEntity>): List<BookingEntity> =
    allBookings.filter { it.sessionId == id && it.status.isActive }

fun CourseSessionEntity.isFull(
    course: CourseEntity?,
    room: RoomEntity?,
    allBookings: List<BookingEntity>
): Boolean = confirmedBookings(allBookings).size >= effectiveCapacity(course, room, allBookings)

fun CourseSessionEntity.occupancyText(
    course: CourseEntity?,
    room: RoomEntity?,
    allBookings: List<BookingEntity>
): String = "${confirmedBookings(allBookings).size}/${effectiveCapacity(course, room, allBookings)}"

fun CourseSessionEntity.timeRange(): String = "${startDate.shortTime()}–${endDate.shortTime()}"

fun CourseEntity.upcomingSessions(allSessions: List<CourseSessionEntity>): List<CourseSessionEntity> {
    val today = now().startOfDay()
    return allSessions
        .filter { it.courseId == id && !it.isCancelled && it.startDate >= today }
        .sortedBy { it.startDate }
}

fun MembershipEntity.details(): String =
    "${planName(null)} · ${expiryDescription()}"

fun CheckInEntity.amountLabel(): String = amountPaid.euro()

package com.presenzepro.app.data

import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Fotografia reattiva di tutti i dati locali.
 * Il database è piccolo e vive solo sul dispositivo: caricare tutte le tabelle e
 * combinarle in memoria semplifica molto UI e servizi.
 */
data class AppData(
    val locations: List<LocationEntity> = emptyList(),
    val rooms: List<RoomEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val plans: List<MembershipPlanEntity> = emptyList(),
    val memberships: List<MembershipEntity> = emptyList(),
    val checkIns: List<CheckInEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val courses: List<CourseEntity> = emptyList(),
    val sessions: List<CourseSessionEntity> = emptyList(),
    val bookings: List<BookingEntity> = emptyList(),
    val instructors: List<InstructorEntity> = emptyList(),
    val staff: List<StaffUserEntity> = emptyList(),
    val audits: List<AuditLogEntity> = emptyList()
) {
    fun location(id: String?): LocationEntity? = id?.let { key -> locations.firstOrNull { it.id == key } }
    fun room(id: String?): RoomEntity? = id?.let { key -> rooms.firstOrNull { it.id == key } }
    fun member(id: String?): MemberEntity? = id?.let { key -> members.firstOrNull { it.id == key } }
    fun plan(id: String?): MembershipPlanEntity? = id?.let { key -> plans.firstOrNull { it.id == key } }
    fun membership(id: String?): MembershipEntity? = id?.let { key -> memberships.firstOrNull { it.id == key } }
    fun course(id: String?): CourseEntity? = id?.let { key -> courses.firstOrNull { it.id == key } }
    fun session(id: String?): CourseSessionEntity? = id?.let { key -> sessions.firstOrNull { it.id == key } }
    fun instructor(id: String?): InstructorEntity? = id?.let { key -> instructors.firstOrNull { it.id == key } }
    fun payment(id: String?): PaymentEntity? = id?.let { key -> payments.firstOrNull { it.id == key } }

    fun locationName(id: String?): String = location(id)?.name ?: "Sede"
    fun memberName(id: String?): String = member(id)?.fullName ?: "—"
    fun planOf(membership: MembershipEntity): MembershipPlanEntity? = plan(membership.planId)

    fun membershipsOf(memberId: String): List<MembershipEntity> =
        memberships.filter { it.memberId == memberId }.sortedByDescending { it.startDate }

    fun checkInsOf(memberId: String): List<CheckInEntity> =
        checkIns.filter { it.memberId == memberId }.sortedByDescending { it.date }

    fun paymentsOf(memberId: String): List<PaymentEntity> =
        payments.filter { it.memberId == memberId }.sortedByDescending { it.date }

    fun bookingsOf(memberId: String): List<BookingEntity> =
        bookings.filter { it.memberId == memberId }

    fun bookingsOfSession(sessionId: String): List<BookingEntity> =
        bookings.filter { it.sessionId == sessionId }

    fun sessionsOfCourse(courseId: String): List<CourseSessionEntity> =
        sessions.filter { it.courseId == courseId }.sortedBy { it.startDate }

    fun roomsOf(locationId: String?): List<RoomEntity> =
        rooms.filter { it.locationId == locationId }

    fun activeMembershipOf(memberId: String, at: Long = now()): MembershipEntity? =
        membershipsOf(memberId)
            .filter { it.isUsable(planOf(it), at) }
            .minByOrNull { it.endDate ?: Long.MAX_VALUE }

    fun bestMembershipFor(memberId: String, locationId: String?, at: Long = now()): MembershipEntity? =
        membershipsOf(memberId)
            .filter { membership ->
                membership.isUsable(planOf(membership), at) &&
                    (locationId == null || membership.isValidFor(planOf(membership), locationId))
            }
            .minByOrNull { it.endDate ?: Long.MAX_VALUE }

    fun activeMemberships(at: Long = now()): List<MembershipEntity> =
        memberships.filter { it.isUsable(planOf(it), at) }

    fun upcomingSessions(limit: Int? = null): List<CourseSessionEntity> {
        val today = now()
        val list = sessions
            .filter { !it.isCancelled && it.startDate >= today.startOfDay() }
            .sortedBy { it.startDate }
        return if (limit != null) list.take(limit) else list
    }
}

@Suppress("UNCHECKED_CAST")
fun observeAppData(dao: AppDao): Flow<AppData> {
    val flows: List<Flow<Any>> = listOf(
        dao.observeLocations(),
        dao.observeRooms(),
        dao.observeMembers(),
        dao.observePlans(),
        dao.observeMemberships(),
        dao.observeCheckIns(),
        dao.observePayments(),
        dao.observeCourses(),
        dao.observeSessions(),
        dao.observeBookings(),
        dao.observeInstructors(),
        dao.observeStaff(),
        dao.observeAudits()
    )
    return combine(flows) { values ->
        AppData(
            locations = values[0] as List<LocationEntity>,
            rooms = values[1] as List<RoomEntity>,
            members = values[2] as List<MemberEntity>,
            plans = values[3] as List<MembershipPlanEntity>,
            memberships = values[4] as List<MembershipEntity>,
            checkIns = values[5] as List<CheckInEntity>,
            payments = values[6] as List<PaymentEntity>,
            courses = values[7] as List<CourseEntity>,
            sessions = values[8] as List<CourseSessionEntity>,
            bookings = values[9] as List<BookingEntity>,
            instructors = values[10] as List<InstructorEntity>,
            staff = values[11] as List<StaffUserEntity>,
            audits = values[12] as List<AuditLogEntity>
        )
    }
}

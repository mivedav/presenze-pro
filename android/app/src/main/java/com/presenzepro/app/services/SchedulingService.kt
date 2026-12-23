package com.presenzepro.app.services

import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.now
import com.presenzepro.app.core.sameDay
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.startOfWeek
import com.presenzepro.app.core.toLocalDate
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isFull
import com.presenzepro.app.domain.timeRange
import com.presenzepro.app.domain.title
import com.presenzepro.app.domain.waitlistBookings
import java.time.ZoneId
import kotlin.math.max

object SchedulingService {

    /**
     * Genera le lezioni ricorrenti del corso per le prossime [weeks] settimane,
     * saltando le date già presenti, quelle passate e quelle in conflitto.
     * Restituisce il numero di lezioni create.
     */
    suspend fun generateSessions(
        dao: AppDao,
        course: CourseEntity,
        weeks: Int,
        at: Long = now()
    ): Int {
        if (!course.isActive) return 0
        val zone = ZoneId.systemDefault()
        val today = at.startOfDay()
        val todayDate = today.toLocalDate()
        val weekStartDate = today.startOfWeek().toLocalDate()
        // weekday Foundation (1=domenica ... 7=sabato) → offset da lunedì (0..6)
        val dayOffset = ((course.weekday + 5) % 7).coerceIn(0, 6)

        val sessions = dao.sessions().toMutableList()
        val createdStarts = mutableListOf<Long>()
        var created = 0

        for (weekOffset in 0 until max(weeks, 1)) {
            val date = weekStartDate.plusWeeks(weekOffset.toLong()).plusDays(dayOffset.toLong())
            val start = date.atTime(course.startHour, course.startMinute).atZone(zone).toInstant().toEpochMilli()
            if (start < today) continue
            if (sessions.any { it.courseId == course.id && it.startDate.sameDay(start) }) continue
            if (createdStarts.any { it.sameDay(start) }) continue

            val end = start + course.durationMinutes.toLong() * 60_000L
            val issues = conflicts(
                dao = dao,
                start = start,
                end = end,
                roomId = course.roomId,
                instructorId = course.instructorId,
                excluding = null
            )
            if (issues.isNotEmpty()) continue

            val session = CourseSessionEntity(
                startDate = start,
                endDate = end,
                courseId = course.id,
                roomId = course.roomId,
                instructorId = course.instructorId
            )
            dao.upsertSession(session)
            sessions.add(session)
            createdStarts.add(start)
            created++
        }
        return created
    }

    /** Controlla sovrapposizioni di sala e istruttore con le altre lezioni non annullate. */
    suspend fun conflicts(
        dao: AppDao,
        start: Long,
        end: Long,
        roomId: String?,
        instructorId: String?,
        excluding: String?
    ): List<String> {
        val sessions = dao.sessions()
        val courses = dao.courses().associateBy { it.id }
        val instructors = dao.instructors().associateBy { it.id }
        val issues = mutableListOf<String>()

        for (session in sessions) {
            if (session.isCancelled) continue
            if (excluding != null && session.id == excluding) continue
            if (!(start < session.endDate && end > session.startDate)) continue

            val title = session.title(courses[session.courseId])
            val range = session.timeRange()
            if (roomId != null && session.roomId == roomId) {
                issues.add("Sala già occupata da $title ($range).")
            }
            if (instructorId != null && session.instructorId == instructorId) {
                val name = instructors[session.instructorId]?.fullName ?: "Istruttore"
                issues.add("$name è già impegnato in $title ($range).")
            }
        }
        return issues
    }

    /** Prima lezione attiva dell'iscritto che si sovrappone all'intervallo, se esiste. */
    fun memberConflict(
        memberId: String,
        bookings: List<BookingEntity>,
        sessions: List<CourseSessionEntity>,
        start: Long,
        end: Long
    ): CourseSessionEntity? {
        val sessionById = sessions.associateBy { it.id }
        return bookings
            .asSequence()
            .filter { it.memberId == memberId && it.status.isActive }
            .mapNotNull { booking -> booking.sessionId?.let { sessionById[it] } }
            .firstOrNull { session ->
                !session.isCancelled && start < session.endDate && end > session.startDate
            }
    }

    suspend fun createSession(
        dao: AppDao,
        course: CourseEntity,
        startDate: Long,
        roomId: String?,
        instructorId: String?,
        capacity: Int?,
        notes: String
    ): CourseSessionEntity {
        val endDate = startDate + course.durationMinutes.toLong() * 60_000L
        val issues = conflicts(
            dao = dao,
            start = startDate,
            end = endDate,
            roomId = roomId,
            instructorId = instructorId,
            excluding = null
        )
        issues.firstOrNull()?.let { throw AppError.Conflict(it) }

        val session = CourseSessionEntity(
            startDate = startDate,
            endDate = endDate,
            courseId = course.id,
            roomId = roomId,
            instructorId = instructorId,
            capacityOverride = capacity,
            notes = notes
        )
        dao.upsertSession(session)
        return session
    }

    /**
     * Prenota un iscritto: confermato se c'è posto, altrimenti in lista d'attesa.
     * Rifiuta lezioni annullate, doppie prenotazioni e sovrapposizioni orarie dell'iscritto.
     */
    suspend fun book(dao: AppDao, member: MemberEntity, session: CourseSessionEntity, at: Long = now()): BookingEntity {
        val current = dao.session(session.id) ?: session
        if (current.isCancelled) throw AppError.Generic("La lezione è stata annullata.")

        val courses = dao.courses()
        val bookings = dao.bookings()
        val sessions = dao.sessions()
        val conflict = memberConflict(member.id, bookings, sessions, current.startDate, current.endDate)
        if (conflict != null) {
            val title = conflict.title(courses.firstOrNull { it.id == conflict.courseId })
            throw AppError.Conflict(
                "${member.fullName} è già prenotato in $title alle ${conflict.startDate.shortTime()}."
            )
        }

        val alreadyBooked = bookings.any {
            it.sessionId == current.id && it.memberId == member.id && it.status.isActive
        }
        if (alreadyBooked) throw AppError.Generic("Prenotazione già presente per questa lezione.")

        val course = courses.firstOrNull { it.id == current.courseId }
        val room = current.roomId?.let { roomId -> dao.room(roomId) }
        val status = if (current.isFull(course, room, bookings)) BookingStatus.waitlist else BookingStatus.confirmed
        val booking = BookingEntity(
            createdAt = at,
            status = status,
            sessionId = current.id,
            memberId = member.id
        )
        dao.upsertBooking(booking)
        return booking
    }

    /**
     * Annulla una prenotazione. Se era confermata/presente e si libera un posto,
     * promuove il primo in lista d'attesa.
     */
    suspend fun cancel(dao: AppDao, booking: BookingEntity) {
        val wasConfirmed = booking.status == BookingStatus.confirmed || booking.status == BookingStatus.attended
        dao.upsertBooking(booking.copy(status = BookingStatus.cancelled))

        if (!wasConfirmed) return
        val session = dao.session(booking.sessionId ?: return) ?: return
        val bookings = dao.bookings()
        val course = session.courseId?.let { dao.course(it) }
        val room = session.roomId?.let { dao.room(it) }
        val next = session.waitlistBookings(bookings).firstOrNull()
        if (next != null && session.confirmedBookings(bookings).size < session.effectiveCapacity(course, room, bookings)) {
            dao.upsertBooking(next.copy(status = BookingStatus.confirmed))
        }
    }

    suspend fun markAttended(dao: AppDao, booking: BookingEntity) {
        dao.upsertBooking(booking.copy(status = BookingStatus.attended))
    }

    suspend fun markNoShow(dao: AppDao, booking: BookingEntity) {
        dao.upsertBooking(booking.copy(status = BookingStatus.noShow))
    }
}

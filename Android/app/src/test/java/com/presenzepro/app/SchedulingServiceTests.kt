package com.presenzepro.app

import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.toLocalDate
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.isFull
import com.presenzepro.app.domain.waitlistBookings
import com.presenzepro.app.services.SchedulingService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class SchedulingServiceTests {
    private lateinit var db: AppDatabase
    private lateinit var dao: AppDao

    @Before
    fun setUp() {
        db = TestSupport.makeDatabase()
        dao = db.dao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun makeRoom(name: String = "Sala 1", capacity: Int = 10, location: LocationEntity): RoomEntity {
        val room = RoomEntity(name = name, capacity = capacity, locationId = location.id)
        dao.upsertRoom(room)
        return room
    }

    private suspend fun makeInstructor(first: String = "Luca", last: String = "Verdi"): InstructorEntity {
        val instructor = InstructorEntity(firstName = first, lastName = last)
        dao.upsertInstructor(instructor)
        return instructor
    }

    private suspend fun makeCourse(
        name: String = "Yoga",
        location: LocationEntity,
        room: RoomEntity?,
        instructor: InstructorEntity?,
        capacity: Int = 10,
        duration: Int = 60,
        weekday: Int,
        hour: Int,
        minute: Int = 0
    ): CourseEntity {
        val course = CourseEntity(
            name = name,
            locationId = location.id,
            roomId = room?.id,
            instructorId = instructor?.id,
            capacity = capacity,
            durationMinutes = duration,
            weekday = weekday,
            startHour = hour,
            startMinute = minute
        )
        dao.upsertCourse(course)
        return course
    }

    /** Domani alle [hour]:[minute], sicuro per i test. */
    private fun tomorrowAt(hour: Int, minute: Int = 0): Long {
        val tomorrow = now().startOfDay().toLocalDate().plusDays(1)
        return tomorrow.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun localDate(millis: Long) =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

    @Test
    fun testGenerateSessionsCreatesFutureSessionsAndIsIdempotent() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val room = makeRoom(location = location)
        val course = makeCourse(
            location = location, room = room, instructor = null,
            weekday = 3, hour = 18, minute = 30
        )

        val created = SchedulingService.generateSessions(dao, course, weeks = 4)
        assertTrue("create=$created", created in 3..4)
        val sessions = dao.sessions().filter { it.courseId == course.id }
        assertEquals(created, sessions.size)

        for (session in sessions) {
            assertTrue(session.startDate > now())
            assertEquals(60 * 60 * 1000L, session.endDate - session.startDate)
            val start = localDate(session.startDate)
            assertEquals(DayOfWeek.TUESDAY, start.dayOfWeek)
            assertEquals(18, start.hour)
            assertEquals(30, start.minute)
            assertEquals(room.id, session.roomId)
        }

        val secondRun = SchedulingService.generateSessions(dao, course, weeks = 4)
        assertEquals(0, secondRun)
    }

    @Test
    fun testGenerateSessionsSkipsInactiveCourse() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val course = makeCourse(
            location = location, room = null, instructor = null,
            weekday = 2, hour = 10
        ).copy(isActive = false)
        dao.upsertCourse(course)

        assertEquals(0, SchedulingService.generateSessions(dao, course, weeks = 4))
        assertTrue(dao.sessions().isEmpty())
    }

    @Test
    fun testCreateSessionDetectsRoomConflict() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val room = makeRoom(location = location)
        val course = makeCourse(
            name = "Yoga", location = location, room = room, instructor = null,
            weekday = 2, hour = 10
        )
        val start = tomorrowAt(hour = 10)

        SchedulingService.createSession(
            dao = dao,
            course = course,
            startDate = start,
            roomId = room.id,
            instructorId = null,
            capacity = null,
            notes = ""
        )

        val overlapping = start + 30 * 60_000L
        val error = TestSupport.expectAppError {
            SchedulingService.createSession(
                dao = dao,
                course = course,
                startDate = overlapping,
                roomId = room.id,
                instructorId = null,
                capacity = null,
                notes = ""
            )
        }
        assertTrue("Atteso Conflict, ricevuto $error", error is AppError.Conflict)
    }

    @Test
    fun testConflictsDetectsInstructorDoubleBooking() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val roomA = makeRoom(name = "Sala A", location = location)
        val roomB = makeRoom(name = "Sala B", location = location)
        val instructor = makeInstructor()
        val yoga = makeCourse(
            name = "Yoga", location = location, room = roomA, instructor = instructor,
            weekday = 2, hour = 10
        )
        val pilates = makeCourse(
            name = "Pilates", location = location, room = roomB, instructor = instructor,
            weekday = 2, hour = 10
        )
        val start = tomorrowAt(hour = 10)
        val end = start + 60 * 60_000L

        SchedulingService.createSession(
            dao = dao,
            course = yoga,
            startDate = start,
            roomId = roomA.id,
            instructorId = instructor.id,
            capacity = null,
            notes = ""
        )

        val issues = SchedulingService.conflicts(
            dao = dao,
            start = start,
            end = end,
            roomId = roomB.id,
            instructorId = instructor.id,
            excluding = null
        )
        assertTrue(issues.isNotEmpty())
        assertTrue(
            issues.any { it.contains("Sala A") || it.contains("Yoga") || it.contains("Istruttore") || it.contains("Luca") }
        )

        val existing = dao.sessions().first { it.courseId == yoga.id }
        assertTrue(
            SchedulingService.conflicts(
                dao = dao,
                start = start,
                end = end,
                roomId = roomA.id,
                instructorId = instructor.id,
                excluding = existing.id
            ).isEmpty()
        )

        val error = TestSupport.expectAppError {
            SchedulingService.createSession(
                dao = dao,
                course = pilates,
                startDate = start,
                roomId = roomB.id,
                instructorId = instructor.id,
                capacity = null,
                notes = ""
            )
        }
        assertTrue(error is AppError.Conflict)
    }

    @Test
    fun testBookingRespectsCapacityAndWaitlistPromotion() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val room = makeRoom(location = location)
        val course = makeCourse(
            location = location, room = room, instructor = null,
            capacity = 5, weekday = 2, hour = 10
        )
        val session = SchedulingService.createSession(
            dao = dao,
            course = course,
            startDate = tomorrowAt(hour = 10),
            roomId = room.id,
            instructorId = null,
            capacity = 1,
            notes = ""
        )
        val first = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-0001")
        val second = TestSupport.makeMember(dao, first = "Bruno", last = "Neri", cardCode = "T-0002")

        val booking1 = SchedulingService.book(dao, first, session)
        assertEquals(BookingStatus.confirmed, booking1.status)
        val fresh = dao.session(session.id)!!
        val bookingsAfterFirst = dao.bookings()
        assertTrue(fresh.isFull(course, room, bookingsAfterFirst))
        assertEquals(1, fresh.effectiveCapacity(course, room, bookingsAfterFirst))

        val booking2 = SchedulingService.book(dao, second, fresh)
        assertEquals(BookingStatus.waitlist, booking2.status)
        assertEquals(1, fresh.waitlistBookings(dao.bookings()).size)

        // Prenotazione duplicata rifiutata.
        TestSupport.expectAppError { SchedulingService.book(dao, second, fresh) }

        // L'annullamento del confermato promuove il primo in lista d'attesa.
        SchedulingService.cancel(dao, booking1)
        val cancelledBooking = dao.booking(booking1.id)!!
        val promotedBooking = dao.booking(booking2.id)!!
        assertEquals(BookingStatus.cancelled, cancelledBooking.status)
        assertEquals(BookingStatus.confirmed, promotedBooking.status)
        val finalSession = dao.session(session.id)!!
        val finalBookings = dao.bookings()
        assertEquals(1, finalSession.confirmedBookings(finalBookings).size)
        assertTrue(finalSession.waitlistBookings(finalBookings).isEmpty())
    }

    @Test
    fun testMemberCannotBeBookedInOverlappingSessions() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val roomA = makeRoom(name = "Sala A", location = location)
        val roomB = makeRoom(name = "Sala B", location = location)
        val courseA = makeCourse(
            name = "Yoga", location = location, room = roomA, instructor = null,
            weekday = 2, hour = 10
        )
        val courseB = makeCourse(
            name = "Pilates", location = location, room = roomB, instructor = null,
            weekday = 2, hour = 10
        )
        val start = tomorrowAt(hour = 10)
        val sessionA = SchedulingService.createSession(
            dao, courseA, start, roomA.id, null, null, ""
        )
        val overlappingStart = start + 30 * 60_000L
        val sessionB = SchedulingService.createSession(
            dao, courseB, overlappingStart, roomB.id, null, null, ""
        )

        val member = TestSupport.makeMember(dao)
        SchedulingService.book(dao, member, sessionA)

        val error = TestSupport.expectAppError {
            SchedulingService.book(dao, member, sessionB)
        }
        assertTrue("Atteso Conflict, ricevuto $error", error is AppError.Conflict)
    }

    @Test
    fun testMarkAttendedAndNoShow() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val room = makeRoom(location = location)
        val course = makeCourse(
            location = location, room = room, instructor = null,
            weekday = 2, hour = 10
        )
        val session = SchedulingService.createSession(
            dao, course, tomorrowAt(hour = 10), room.id, null, null, ""
        )
        val first = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-0001")
        val second = TestSupport.makeMember(dao, first = "Bruno", last = "Neri", cardCode = "T-0002")
        val booking1 = SchedulingService.book(dao, first, session)
        val booking2 = SchedulingService.book(dao, second, session)

        SchedulingService.markAttended(dao, booking1)
        SchedulingService.markNoShow(dao, booking2)

        assertEquals(BookingStatus.attended, dao.booking(booking1.id)!!.status)
        assertEquals(BookingStatus.noShow, dao.booking(booking2.id)!!.status)
        val fresh = dao.session(session.id)!!
        val bookings = dao.bookings()
        assertEquals(1, fresh.confirmedBookings(bookings).size)
        assertFalse(fresh.isFull(course, room, bookings))
    }

    @Test
    fun testCancelledSessionRejectsBookings() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val course = makeCourse(
            location = location, room = null, instructor = null,
            weekday = 2, hour = 10
        )
        val session = SchedulingService.createSession(
            dao, course, tomorrowAt(hour = 10), null, null, null, ""
        )
        val cancelled = session.copy(isCancelled = true)
        dao.upsertSession(cancelled)
        val member = TestSupport.makeMember(dao)

        val error = TestSupport.expectAppError { SchedulingService.book(dao, member, cancelled) }
        assertTrue("Atteso Generic, ricevuto $error", error is AppError.Generic)
    }
}

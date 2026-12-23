package com.presenzepro.app

import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.services.CourseExcelService
import com.presenzepro.app.services.CourseExportGroup
import com.presenzepro.app.services.XlsxReader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CourseExcelServiceTests {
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

    private data class Fixture(
        val locationA: String,
        val locationB: String,
        val yogaA: CourseEntity,
        val pilatesB: CourseEntity,
        val yogaB: CourseEntity
    )

    private suspend fun fixture(): Fixture {
        val locationA = TestSupport.makeLocation(dao, name = "Sede Centro")
        val locationB = TestSupport.makeLocation(dao, name = "Sede Nord")
        val roomA = RoomEntity(name = "Sala Yoga", capacity = 10, locationId = locationA.id)
        val roomB = RoomEntity(name = "Sala Pilates", capacity = 8, locationId = locationB.id)
        dao.upsertRooms(listOf(roomA, roomB))
        val marco = InstructorEntity(firstName = "Marco", lastName = "Rossi", phone = "333111", email = "marco@example.it")
        val giulia = InstructorEntity(firstName = "Giulia", lastName = "Bianchi", phone = "333222", email = "giulia@example.it")
        dao.upsertInstructors(listOf(marco, giulia))

        val yogaA = CourseEntity(
            name = "Yoga", locationId = locationA.id, roomId = roomA.id, instructorId = marco.id,
            capacity = 8, durationMinutes = 60, weekday = 2, startHour = 18, startMinute = 30,
            details = "Yoga dolce"
        )
        val pilatesB = CourseEntity(
            name = "Pilates", locationId = locationB.id, roomId = roomB.id, instructorId = giulia.id,
            capacity = 6, durationMinutes = 50, weekday = 3, startHour = 19, startMinute = 0
        )
        val yogaB = CourseEntity(
            name = "Yoga", locationId = locationB.id, roomId = roomB.id, instructorId = giulia.id,
            capacity = 10, durationMinutes = 75, weekday = 4, startHour = 10, startMinute = 0,
            isActive = false
        )
        dao.upsertCourses(listOf(yogaA, pilatesB, yogaB))

        val dayStart = now().startOfDay()
        val sessionFuture = CourseSessionEntity(
            startDate = dayStart + 24 * 3600 * 1000 + 18 * 3600 * 1000 + 30 * 60 * 1000,
            endDate = dayStart + 24 * 3600 * 1000 + 19 * 3600 * 1000 + 30 * 60 * 1000,
            courseId = yogaA.id, roomId = roomA.id, instructorId = marco.id
        )
        val sessionPast = CourseSessionEntity(
            startDate = dayStart - 2 * 24 * 3600 * 1000,
            endDate = dayStart - 2 * 24 * 3600 * 1000 + 3600 * 1000,
            courseId = yogaA.id, roomId = roomA.id, instructorId = marco.id
        )
        val sessionCancelled = CourseSessionEntity(
            startDate = dayStart + 48 * 3600 * 1000,
            endDate = dayStart + 49 * 3600 * 1000,
            courseId = yogaA.id, roomId = roomA.id, instructorId = marco.id,
            isCancelled = true
        )
        val sessionPilates = CourseSessionEntity(
            startDate = dayStart + 24 * 3600 * 1000 + 19 * 3600 * 1000,
            endDate = dayStart + 24 * 3600 * 1000 + 20 * 3600 * 1000,
            courseId = pilatesB.id, roomId = roomB.id, instructorId = giulia.id,
            capacityOverride = 5
        )
        dao.upsertSessions(listOf(sessionFuture, sessionPast, sessionCancelled, sessionPilates))
        val m1 = TestSupport.makeMember(dao, first = "A", last = "Uno", cardCode = "T-1")
        val m2 = TestSupport.makeMember(dao, first = "B", last = "Due", cardCode = "T-2")
        val m3 = TestSupport.makeMember(dao, first = "C", last = "Tre", cardCode = "T-3")
        dao.upsertBookings(
            listOf(
                BookingEntity(sessionId = sessionFuture.id, memberId = m1.id, status = BookingStatus.confirmed),
                BookingEntity(sessionId = sessionFuture.id, memberId = m2.id, status = BookingStatus.attended),
                BookingEntity(sessionId = sessionFuture.id, memberId = m3.id, status = BookingStatus.waitlist),
                BookingEntity(sessionId = sessionFuture.id, memberId = m1.id, status = BookingStatus.cancelled),
                BookingEntity(sessionId = sessionPast.id, memberId = m1.id, status = BookingStatus.confirmed),
                BookingEntity(sessionId = sessionPilates.id, memberId = m1.id, status = BookingStatus.confirmed)
            )
        )
        return Fixture(locationA.id, locationB.id, yogaA, pilatesB, yogaB)
    }

    @Test
    fun testExportByLocationGroupsAndStats() = runBlocking {
        fixture()
        val bytes = CourseExcelService.export(dao, CourseExportGroup.LOCATION, at = now())
        val sheets = XlsxReader.read(bytes)
        assertEquals(listOf("Corsi", "Riepilogo"), sheets.map { it.name })
        val courseRows = sheets[0].rows
        val header = courseRows[0]
        fun idx(name: String) = header.indexOf(name)
        // ordinamento per sede: Sede Centro (Yoga), poi Sede Nord (Pilates, Yoga)
        assertEquals(4, courseRows.size)
        assertEquals("Sede Centro", courseRows[1][idx("Sede")])
        assertEquals("Yoga", courseRows[1][idx("Disciplina")])
        assertEquals("Marco Rossi", courseRows[1][idx("Istruttore")])
        assertEquals("Sala Yoga", courseRows[1][idx("Sala")])
        assertEquals("Lunedì", courseRows[1][idx("Giorno")])
        assertEquals("18:30", courseRows[1][idx("Orario")])
        assertEquals("60", courseRows[1][idx("Durata (min)")])
        assertEquals("1", courseRows[1][idx("Lezioni future")])
        assertEquals("2", courseRows[1][idx("Prenotati")])
        assertEquals("1", courseRows[1][idx("Lista d'attesa")])
        assertEquals("8", courseRows[1][idx("Posti disponibili totali")])
        assertEquals("25", courseRows[1][idx("Occupazione media (%)")])
        assertTrue(courseRows[1][idx("Prossima lezione")].contains("18:30"))

        assertEquals("Sede Nord", courseRows[2][idx("Sede")])
        assertEquals("Pilates", courseRows[2][idx("Disciplina")])
        assertEquals("5", courseRows[2][idx("Posti disponibili totali")])
        assertEquals("20", courseRows[2][idx("Occupazione media (%)")])
        assertEquals("Sede Nord", courseRows[3][idx("Sede")])
        assertEquals("Yoga", courseRows[3][idx("Disciplina")])
        assertEquals("Disattivo", courseRows[3][idx("Stato")])
        assertEquals("0", courseRows[3][idx("Lezioni future")])

        val summary = sheets[1].rows
        assertEquals("Sede", summary[0][0])
        assertEquals(3, summary.size)
        // Sede Centro
        assertEquals("Sede Centro", summary[1][0])
        assertEquals("1", summary[1][1])
        assertEquals("1", summary[1][2])
        assertEquals("1", summary[1][3])
        assertEquals("2", summary[1][4])
        assertEquals("1", summary[1][5])
        assertEquals("8", summary[1][6])
        assertEquals("25", summary[1][7])
        // Sede Nord
        assertEquals("Sede Nord", summary[2][0])
        assertEquals("2", summary[2][1])
        assertEquals("1", summary[2][2])
        assertEquals("1", summary[2][3])
        assertEquals("1", summary[2][4])
        assertEquals("0", summary[2][5])
        assertEquals("5", summary[2][6])
        assertEquals("20", summary[2][7])
    }

    @Test
    fun testExportByDisciplineAndInstructor() = runBlocking {
        fixture()
        val byDiscipline = XlsxReader.read(CourseExcelService.export(dao, CourseExportGroup.DISCIPLINE, at = now()))
        val disciplineRows = byDiscipline[0].rows
        // Pilates, poi Yoga (Centro) e Yoga (Nord)
        assertEquals("Pilates", disciplineRows[1][1])
        assertEquals("Yoga", disciplineRows[2][1])
        assertEquals("Sede Centro", disciplineRows[2][0])
        assertEquals("Yoga", disciplineRows[3][1])
        assertEquals("Sede Nord", disciplineRows[3][0])
        val disciplineSummary = byDiscipline[1].rows
        assertEquals("Disciplina", disciplineSummary[0][0])
        assertEquals("Pilates", disciplineSummary[1][0])
        assertEquals("Yoga", disciplineSummary[2][0])
        assertEquals("2", disciplineSummary[2][4])
        assertEquals("8", disciplineSummary[2][6])

        val byInstructor = XlsxReader.read(CourseExcelService.export(dao, CourseExportGroup.INSTRUCTOR, at = now()))
        val instructorRows = byInstructor[0].rows
        // Giulia Bianchi (Pilates, Yoga) poi Marco Rossi (Yoga)
        assertEquals("Giulia Bianchi", instructorRows[1][2])
        assertEquals("Giulia Bianchi", instructorRows[2][2])
        assertEquals("Marco Rossi", instructorRows[3][2])
        val summary = byInstructor[1].rows
        assertEquals("Istruttore", summary[0][0])
        assertEquals("Giulia Bianchi", summary[1][0])
        assertEquals("2", summary[1][1])
        assertEquals("Marco Rossi", summary[2][0])
        assertEquals("1", summary[2][1])
    }
}

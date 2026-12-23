package com.presenzepro.app

import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.toLocalDate
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.services.ReportingService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneId
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class ReportingServiceTests {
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

    private fun date(daysAgo: Int, hour: Int = 12): Long {
        val day = now().startOfDay().toLocalDate().minusDays(daysAgo.toLong())
        return day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun tomorrowStart(): Long =
        now().startOfDay().toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()

    private suspend fun makePayment(
        amount: Double,
        method: PaymentMethod,
        daysAgo: Int,
        location: LocationEntity? = null,
        receipt: String = "RIC-1"
    ) {
        dao.upsertPayment(
            PaymentEntity(
                date = date(daysAgo = daysAgo),
                amount = amount,
                method = method,
                locationId = location?.id,
                receiptNumber = receipt,
                kind = "membership"
            )
        )
    }

    @Test
    fun testFilteredTotalAndAverageTicket() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val from = date(daysAgo = 6, hour = 0)
        val to = tomorrowStart()

        makePayment(50.0, PaymentMethod.cash, 5, locationA)
        makePayment(30.0, PaymentMethod.card, 2, locationB)
        makePayment(100.0, PaymentMethod.cash, 10, locationA)

        val payments = dao.payments()
        assertEquals(2, ReportingService.filtered(payments, from, to, null).size)
        assertEquals(80.0, ReportingService.total(payments, from, to, null), 0.001)
        assertEquals(50.0, ReportingService.total(payments, from, to, locationA.id), 0.001)
        assertEquals(40.0, ReportingService.averageTicket(payments, from, to, null), 0.001)
        assertEquals(0.0, ReportingService.averageTicket(payments, from, to, UUID.randomUUID().toString()), 0.001)
    }

    @Test
    fun testMethodAndLocationTotals() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val from = date(daysAgo = 6, hour = 0)
        val to = tomorrowStart()

        makePayment(50.0, PaymentMethod.cash, 5, locationA, "RIC-1")
        makePayment(30.0, PaymentMethod.card, 2, locationB, "RIC-2")
        makePayment(20.0, PaymentMethod.cash, 1, locationA, "RIC-3")

        val payments = dao.payments()
        val methods = ReportingService.methodTotals(payments, from, to, null)
        assertEquals(2, methods.size)
        assertEquals(PaymentMethod.cash, methods.first().method)
        assertEquals(70.0, methods.first().amount, 0.001)
        assertEquals(2, methods.first().count)
        assertEquals(PaymentMethod.card, methods.last().method)

        val locations = ReportingService.locationTotals(payments, listOf(locationA, locationB), from, to)
        assertEquals(2, locations.size)
        assertEquals(locationA.id, locations.first().id)
        assertEquals(70.0, locations.first().amount, 0.001)
        assertEquals(2, locations.first().count)
        assertEquals(1, locations.last().count)
    }

    @Test
    fun testDailyRevenueCoversSevenDays() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        makePayment(40.0, PaymentMethod.cash, 0, location)
        makePayment(60.0, PaymentMethod.card, 0, location)
        makePayment(25.0, PaymentMethod.cash, 3, location)
        makePayment(999.0, PaymentMethod.cash, 20, location)

        val payments = dao.payments()
        val data = ReportingService.dailyRevenue(payments, days = 7, locationId = location.id)

        assertEquals(7, data.size)
        assertEquals(100.0, data.last().amount, 0.001)
        assertEquals(25.0, data[3].amount, 0.001)
        assertEquals(125.0, data.sumOf { it.amount }, 0.001)
        assertTrue(data.last().date.let { java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() } == now().startOfDay().toLocalDate())
    }

    @Test
    fun testEntryCountFiltersByDateAndLocation() = runBlocking {
        val locationA = TestSupport.makeLocation(dao, name = "A")
        val locationB = TestSupport.makeLocation(dao, name = "B")
        val from = date(daysAgo = 6, hour = 0)
        val to = tomorrowStart()

        listOf(
            CheckInEntity(date = date(1), locationId = locationA.id),
            CheckInEntity(date = date(2), locationId = locationA.id),
            CheckInEntity(date = date(1), locationId = locationB.id),
            CheckInEntity(date = date(15), locationId = locationA.id)
        ).forEach { dao.upsertCheckIn(it) }

        val all = dao.checkIns()
        assertEquals(3, ReportingService.entryCount(all, from, to, null))
        assertEquals(2, ReportingService.entryCount(all, from, to, locationA.id))
        assertEquals(1, ReportingService.entryCount(all, from, to, locationB.id))
    }

    @Test
    fun testOccupancyComputesRateFromConfirmedBookings() = runBlocking {
        val location = TestSupport.makeLocation(dao)
        val room = RoomEntity(name = "Sala", capacity = 4, locationId = location.id)
        dao.upsertRoom(room)
        val course = CourseEntity(
            name = "Yoga", locationId = location.id, roomId = room.id,
            capacity = 4, durationMinutes = 60, weekday = 2, startHour = 10
        )
        dao.upsertCourse(course)
        val start = date(daysAgo = 1, hour = 10)
        val session = CourseSessionEntity(
            startDate = start,
            endDate = start + 60 * 60_000L,
            courseId = course.id,
            roomId = room.id
        )
        dao.upsertSession(session)

        val first = TestSupport.makeMember(dao, first = "A", last = "Uno", cardCode = "T-1")
        val second = TestSupport.makeMember(dao, first = "B", last = "Due", cardCode = "T-2")
        val third = TestSupport.makeMember(dao, first = "C", last = "Tre", cardCode = "T-3")
        dao.upsertBooking(BookingEntity(status = BookingStatus.confirmed, sessionId = session.id, memberId = first.id))
        dao.upsertBooking(BookingEntity(status = BookingStatus.attended, sessionId = session.id, memberId = second.id))
        dao.upsertBooking(BookingEntity(status = BookingStatus.cancelled, sessionId = session.id, memberId = third.id))

        dao.upsertSession(
            CourseSessionEntity(
                startDate = start,
                endDate = start + 60 * 60_000L,
                courseId = course.id,
                roomId = room.id,
                isCancelled = true
            )
        )

        val from = date(daysAgo = 6, hour = 0)
        val to = tomorrowStart()
        val rows = ReportingService.occupancy(
            sessions = dao.sessions(),
            bookings = dao.bookings(),
            courses = dao.courses(),
            rooms = dao.rooms(),
            from = from,
            to = to
        )

        assertEquals(1, rows.size)
        assertEquals(2, rows.first().booked)
        assertEquals(4, rows.first().capacity)
        assertEquals(0.5, rows.first().rate, 0.001)
    }
}

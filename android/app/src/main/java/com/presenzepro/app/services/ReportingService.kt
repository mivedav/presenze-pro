package com.presenzepro.app.services

import com.presenzepro.app.core.dayMonth
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.title
import java.time.LocalDate

data class DailyRevenue(val date: Long, val amount: Double)
data class MethodTotal(val method: PaymentMethod, val amount: Double, val count: Int)
data class LocationRevenue(val id: String, val name: String, val amount: Double, val count: Int)
data class OccupancyRow(val id: String, val name: String, val booked: Int, val capacity: Int) {
    val rate: Double get() = if (capacity > 0) booked.toDouble() / capacity.toDouble() else 0.0
}

/** Calcoli per dashboard e report: funzioni pure su liste (facili da testare). */
object ReportingService {

    fun filtered(
        payments: List<PaymentEntity>,
        from: Long,
        to: Long,
        locationId: String?
    ): List<PaymentEntity> = payments.filter { payment ->
        if (payment.date < from || payment.date >= to) return@filter false
        if (locationId != null) payment.locationId == locationId else true
    }

    fun total(
        payments: List<PaymentEntity>,
        from: Long,
        to: Long,
        locationId: String?
    ): Double = filtered(payments, from, to, locationId).sumOf { it.amount }

    fun dailyRevenue(
        payments: List<PaymentEntity>,
        days: Int,
        locationId: String?,
        endingOn: Long = now()
    ): List<DailyRevenue> {
        val endDate: LocalDate = endingOn.startOfDay().let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        val results = mutableListOf<DailyRevenue>()
        for (offset in (days - 1) downTo 0) {
            val dayDate = endDate.minusDays(offset.toLong())
            val day = dayDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val next = dayDate.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val amount = filtered(payments, day, next, locationId).sumOf { it.amount }
            results.add(DailyRevenue(date = day, amount = amount))
        }
        return results
    }

    fun methodTotals(
        payments: List<PaymentEntity>,
        from: Long,
        to: Long,
        locationId: String?
    ): List<MethodTotal> {
        val matching = filtered(payments, from, to, locationId)
        return PaymentMethod.entries
            .mapNotNull { method ->
                val items = matching.filter { it.method == method }
                if (items.isEmpty()) null
                else MethodTotal(method = method, amount = items.sumOf { it.amount }, count = items.size)
            }
            .sortedByDescending { it.amount }
    }

    fun locationTotals(
        payments: List<PaymentEntity>,
        locations: List<LocationEntity>,
        from: Long,
        to: Long
    ): List<LocationRevenue> = locations
        .mapNotNull { location ->
            val items = filtered(payments, from, to, location.id)
            if (items.isEmpty()) null
            else LocationRevenue(
                id = location.id,
                name = location.name,
                amount = items.sumOf { it.amount },
                count = items.size
            )
        }
        .sortedByDescending { it.amount }

    fun entryCount(
        checkIns: List<CheckInEntity>,
        from: Long,
        to: Long,
        locationId: String?
    ): Int = checkIns.count { checkIn ->
        if (checkIn.date < from || checkIn.date >= to) return@count false
        if (locationId != null) checkIn.locationId == locationId else true
    }

    fun occupancy(
        sessions: List<CourseSessionEntity>,
        bookings: List<BookingEntity>,
        courses: List<CourseEntity>,
        rooms: List<RoomEntity>,
        from: Long,
        to: Long
    ): List<OccupancyRow> {
        val courseById = courses.associateBy { it.id }
        val roomById = rooms.associateBy { it.id }
        return sessions
            .filter { !it.isCancelled && it.startDate >= from && it.startDate < to }
            .sortedBy { it.startDate }
            .map { session ->
                val course = courseById[session.courseId]
                val room = roomById[session.roomId]
                OccupancyRow(
                    id = session.id,
                    name = "${session.title(course)} · ${session.startDate.dayMonth()} ${session.startDate.shortTime()}",
                    booked = session.confirmedBookings(bookings).size,
                    capacity = session.effectiveCapacity(course, room, bookings)
                )
            }
    }

    fun averageTicket(
        payments: List<PaymentEntity>,
        from: Long,
        to: Long,
        locationId: String?
    ): Double {
        val matching = filtered(payments, from, to, locationId)
        if (matching.isEmpty()) return 0.0
        return matching.sumOf { it.amount } / matching.size.toDouble()
    }
}

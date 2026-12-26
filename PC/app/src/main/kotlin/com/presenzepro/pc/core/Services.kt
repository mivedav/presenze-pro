package com.presenzepro.pc.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max

class DomainException(message: String) : Exception(message)

private fun StoreData.log(action: String, details: String, actor: String, at: Long): StoreData =
    copy(audits = audits + AuditLog(date = at, actor = actor, action = action, details = details))

object ReceiptNumbers {
    fun next(payments: List<Payment>, at: Long = now()): String {
        val year = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).year
        val count = payments.count { it.receiptNumber.contains("-$year-") } + 1
        return String.format(Locale.ITALY, "RIC-%d-%04d", year, count)
    }
}

object SubscriptionOps {
    fun createMembership(
        data: StoreData,
        member: Member,
        plan: MembershipPlan,
        locationId: String?,
        startDate: Long,
        price: Double,
        actor: String,
        at: Long = now()
    ): Pair<StoreData, Membership> {
        val endDate: Long? = when (plan.type) {
            PlanType.time -> startDate.addDaysKeepingTime(max(plan.durationDays, 1))
            PlanType.credits -> if (plan.validityDays > 0) startDate.addDaysKeepingTime(plan.validityDays) else null
        }
        val membership = Membership(
            memberId = member.id,
            planId = plan.id,
            startDate = startDate,
            endDate = endDate,
            creditsRemaining = if (plan.type == PlanType.credits) plan.credits else 0,
            pricePaid = price,
            purchasedAtLocationId = locationId,
            graceDays = plan.graceDays,
            createdAt = at
        )
        val updated = data.copy(memberships = data.memberships + membership)
            .log(AuditActions.NEW_MEMBERSHIP, "${member.fullName} • ${plan.name} • ${price.euro()}", actor, at)
        return updated to membership
    }

    fun sellMembership(
        data: StoreData,
        member: Member,
        plan: MembershipPlan,
        location: Location,
        startDate: Long,
        price: Double,
        method: PaymentMethod,
        operatorName: String,
        at: Long = now()
    ): Pair<StoreData, Membership> {
        val (withMembership, membership) = createMembership(
            data, member, plan, location.id, startDate, price, operatorName, at
        )
        val payment = Payment(
            date = at,
            amount = price,
            method = method,
            memberId = member.id,
            membershipId = membership.id,
            locationId = location.id,
            receiptNumber = ReceiptNumbers.next(withMembership.payments, at),
            kind = "membership",
            note = plan.name
        )
        return withMembership.copy(payments = withMembership.payments + payment) to membership
    }

    fun freeze(data: StoreData, membership: Membership, actor: String, at: Long = now()): StoreData {
        val plan = data.plan(membership.planId)
        if (!membership.canFreeze(plan)) {
            throw DomainException("Sospensione non consentita per questo abbonamento.")
        }
        val updated = membership.copy(
            isSuspended = true,
            suspendedAt = at,
            freezeCount = membership.freezeCount + 1
        )
        return data.copy(memberships = data.memberships.map { if (it.id == membership.id) updated else it })
            .log(AuditActions.FREEZE, data.member(membership.memberId)?.fullName ?: "—", actor, at)
    }

    fun unfreeze(data: StoreData, membership: Membership, actor: String, at: Long = now()): StoreData {
        if (!membership.isSuspended) return data
        var newEnd = membership.endDate
        val suspendedAt = membership.suspendedAt
        if (suspendedAt != null && newEnd != null) {
            val frozenDays = suspendedAt.startOfDay().daysBetween(at.startOfDay())
            if (frozenDays > 0) newEnd = newEnd.addDaysKeepingTime(frozenDays)
        }
        val updated = membership.copy(isSuspended = false, suspendedAt = null, endDate = newEnd)
        return data.copy(memberships = data.memberships.map { if (it.id == membership.id) updated else it })
            .log(AuditActions.UNFREEZE, data.member(membership.memberId)?.fullName ?: "—", actor, at)
    }

    fun cancel(data: StoreData, membership: Membership, actor: String, at: Long = now()): StoreData {
        val updated = membership.copy(isCancelled = true, isSuspended = false)
        return data.copy(memberships = data.memberships.map { if (it.id == membership.id) updated else it })
            .log(AuditActions.CANCEL_MEMBERSHIP, data.member(membership.memberId)?.fullName ?: "—", actor, at)
    }

    fun bestMembership(
        data: StoreData,
        memberId: String,
        locationId: String?,
        at: Long = now()
    ): Membership? = data.memberships
        .filter { it.memberId == memberId }
        .filter { m ->
            val plan = data.plan(m.planId)
            m.isUsable(plan, at) && (locationId == null || m.isValidFor(plan, locationId))
        }
        .minByOrNull { it.endDate ?: Long.MAX_VALUE }

    fun expiring(
        data: StoreData,
        withinDays: Int,
        locationId: String? = null,
        at: Long = now()
    ): List<Membership> = data.memberships
        .filter { m ->
            val plan = data.plan(m.planId)
            if (!m.isUsable(plan, at)) return@filter false
            val remaining = m.daysRemaining(at) ?: return@filter false
            if (remaining < 0 || remaining > withinDays) return@filter false
            if (locationId != null) m.isValidFor(plan, locationId) else true
        }
        .sortedBy { it.daysRemaining(at) ?: 0 }
}

object CheckInOps {
    fun hasCheckedInToday(checkIns: List<CheckIn>, memberId: String, locationId: String?, at: Long = now()): Boolean =
        checkIns.any { it.memberId == memberId && it.date.sameDay(at) && (locationId == null || it.locationId == locationId) }

    fun checkInsToday(checkIns: List<CheckIn>, locationId: String?, at: Long = now()): List<CheckIn> =
        checkIns.filter { it.date.sameDay(at) && (locationId == null || it.locationId == locationId) }
            .sortedByDescending { it.date }

    fun checkIn(
        data: StoreData,
        member: Member,
        location: Location,
        membership: Membership?,
        blockDuplicates: Boolean,
        operatorName: String,
        at: Long = now()
    ): Pair<StoreData, CheckIn> {
        if (!member.isActive) throw DomainException("L'iscritto è disattivato.")
        val resolved = membership ?: SubscriptionOps.bestMembership(data, member.id, location.id, at)
            ?: throw DomainException("Nessun abbonamento attivo per questo iscritto.")
        val plan = data.plan(resolved.planId)
        if (!resolved.isValidFor(plan, location.id)) throw DomainException("Abbonamento non valido per questa sede.")
        if (!resolved.isUsable(plan, at)) {
            throw DomainException(
                if (resolved.status(plan, at) == MembershipStatus.exhausted) "Crediti esauriti."
                else "Abbonamento scaduto."
            )
        }
        if (blockDuplicates && hasCheckedInToday(data.checkIns, member.id, location.id, at)) {
            throw DomainException("Ingresso già registrato oggi per questa sede.")
        }
        var updatedData = data
        var updatedMembership = resolved
        if (plan?.type == PlanType.credits) {
            if (resolved.creditsRemaining <= 0) throw DomainException("Crediti esauriti.")
            updatedMembership = resolved.copy(creditsRemaining = resolved.creditsRemaining - 1)
            updatedData = updatedData.copy(
                memberships = updatedData.memberships.map { if (it.id == resolved.id) updatedMembership else it }
            )
        }
        val checkIn = CheckIn(
            date = at,
            kind = CheckInKind.membership,
            memberId = member.id,
            membershipId = updatedMembership.id,
            locationId = location.id,
            operatorName = operatorName
        )
        updatedData = updatedData.copy(checkIns = updatedData.checkIns + checkIn)
            .log(AuditActions.CHECK_IN, "${member.fullName} • ${location.name}", operatorName, at)
        return updatedData to checkIn
    }

    fun sellSingleEntry(
        data: StoreData,
        member: Member?,
        guestName: String,
        location: Location,
        amount: Double,
        method: PaymentMethod,
        operatorName: String,
        at: Long = now()
    ): Pair<StoreData, CheckIn> {
        if (member == null && guestName.trim().isEmpty()) {
            throw DomainException("Indica l'iscritto o il nome dell'ospite.")
        }
        val note = if (member == null) guestName.trim() else ""
        val payment = Payment(
            date = at,
            amount = amount,
            method = method,
            memberId = member?.id,
            locationId = location.id,
            receiptNumber = ReceiptNumbers.next(data.payments, at),
            kind = "singleEntry",
            note = note
        )
        val checkIn = CheckIn(
            date = at,
            kind = CheckInKind.singleEntry,
            memberId = member?.id,
            locationId = location.id,
            amountPaid = amount,
            operatorName = operatorName,
            note = note
        )
        val updated = data.copy(payments = data.payments + payment, checkIns = data.checkIns + checkIn)
            .log(
                AuditActions.SINGLE_ENTRY,
                "${member?.fullName ?: guestName.trim()} • ${location.name} • ${amount.euro()}",
                operatorName, at
            )
        return updated to checkIn
    }
}

object SchedulingOps {
    fun conflicts(
        data: StoreData,
        start: Long,
        end: Long,
        roomId: String?,
        instructorId: String?,
        excluding: String? = null
    ): List<String> {
        val issues = mutableListOf<String>()
        for (session in data.sessions) {
            if (session.isCancelled) continue
            if (excluding != null && session.id == excluding) continue
            if (!(start < session.endDate && end > session.startDate)) continue
            val course = data.course(session.courseId)
            val title = course?.name ?: "Corso"
            val range = session.timeRange
            if (roomId != null && session.roomId == roomId) {
                issues.add("Sala già occupata da $title ($range).")
            }
            if (instructorId != null && session.instructorId == instructorId) {
                val name = data.instructor(instructorId)?.fullName ?: "Istruttore"
                issues.add("$name è già impegnato in $title ($range).")
            }
        }
        return issues
    }

    fun memberConflict(
        data: StoreData,
        memberId: String,
        start: Long,
        end: Long
    ): CourseSession? {
        val activeSessionIds = data.bookings.filter { it.memberId == memberId && it.status.isActive }
            .mapNotNull { it.sessionId }.toSet()
        return data.sessions.firstOrNull { session ->
            session.id in activeSessionIds && !session.isCancelled && start < session.endDate && end > session.startDate
        }
    }

    fun generateSessions(data: StoreData, course: Course, weeks: Int, at: Long = now()): Pair<StoreData, Int> {
        if (!course.isActive) return data to 0
        val zone = ZoneId.systemDefault()
        val today = at.startOfDay()
        val todayDate = today.toLocalDate()
        val weekStartDate = today.startOfWeek().toLocalDate()
        val dayOffset = ((course.weekday + 5) % 7).coerceIn(0, 6)
        val sessions = data.sessions.toMutableList()
        val createdStarts = mutableListOf<Long>()
        var created = 0
        for (weekOffset in 0 until max(weeks, 1)) {
            val date = weekStartDate.plusWeeks(weekOffset.toLong()).plusDays(dayOffset.toLong())
            val start = date.atTime(course.startHour, course.startMinute).atZone(zone).toInstant().toEpochMilli()
            if (start < today) continue
            if (sessions.any { it.courseId == course.id && it.startDate.sameDay(start) }) continue
            if (createdStarts.any { it.sameDay(start) }) continue
            val end = start + course.durationMinutes.toLong() * 60_000L
            if (conflicts(data.copy(sessions = sessions), start, end, course.roomId, course.instructorId).isNotEmpty()) continue
            val session = CourseSession(
                startDate = start, endDate = end, courseId = course.id,
                roomId = course.roomId, instructorId = course.instructorId
            )
            sessions.add(session)
            createdStarts.add(start)
            created++
        }
        return data.copy(sessions = sessions) to created
    }

    fun createSession(
        data: StoreData,
        course: Course,
        startDate: Long,
        roomId: String?,
        instructorId: String?,
        capacity: Int?,
        notes: String
    ): Pair<StoreData, CourseSession> {
        val endDate = startDate + course.durationMinutes.toLong() * 60_000L
        conflicts(data, startDate, endDate, roomId, instructorId).firstOrNull()?.let { throw DomainException(it) }
        val session = CourseSession(
            startDate = startDate, endDate = endDate, courseId = course.id,
            roomId = roomId, instructorId = instructorId, capacityOverride = capacity, notes = notes
        )
        return data.copy(sessions = data.sessions + session) to session
    }

    fun book(data: StoreData, member: Member, session: CourseSession, at: Long = now()): Pair<StoreData, Booking> {
        val current = data.session(session.id) ?: session
        if (current.isCancelled) throw DomainException("La lezione è stata annullata.")
        memberConflict(data, member.id, current.startDate, current.endDate)?.let { conflict ->
            val title = data.course(conflict.courseId)?.name ?: "Corso"
            throw DomainException("${member.fullName} è già prenotato in $title alle ${conflict.startDate.shortTime()}.")
        }
        val already = data.bookings.any { it.sessionId == current.id && it.memberId == member.id && it.status.isActive }
        if (already) throw DomainException("Prenotazione già presente per questa lezione.")
        val course = data.course(current.courseId)
        val room = data.room(current.roomId)
        val status = if (current.isFull(course, room, data.bookings)) BookingStatus.waitlist else BookingStatus.confirmed
        val booking = Booking(createdAt = at, status = status, sessionId = current.id, memberId = member.id)
        return data.copy(bookings = data.bookings + booking) to booking
    }

    fun cancelBooking(data: StoreData, booking: Booking): StoreData {
        val wasConfirmed = booking.status == BookingStatus.confirmed || booking.status == BookingStatus.attended
        var updated = data.copy(bookings = data.bookings.map {
            if (it.id == booking.id) it.copy(status = BookingStatus.cancelled) else it
        })
        if (!wasConfirmed) return updated
        val session = updated.session(booking.sessionId) ?: return updated
        val course = updated.course(session.courseId)
        val room = updated.room(session.roomId)
        val next = session.waitlistBookings(updated.bookings).firstOrNull() ?: return updated
        if (session.confirmedBookings(updated.bookings).size < session.effectiveCapacity(course, room)) {
            updated = updated.copy(bookings = updated.bookings.map {
                if (it.id == next.id) it.copy(status = BookingStatus.confirmed) else it
            })
        }
        return updated
    }

    fun setBookingStatus(data: StoreData, booking: Booking, status: BookingStatus): StoreData =
        data.copy(bookings = data.bookings.map { if (it.id == booking.id) it.copy(status = status) else it })

    fun markCourseAttendance(
        data: StoreData,
        booking: Booking,
        operatorName: String,
        at: Long = now()
    ): StoreData {
        val session = data.session(booking.sessionId) ?: throw DomainException("Lezione non trovata.")
        val member = data.member(booking.memberId) ?: throw DomainException("Iscritto non trovato.")
        val locationId = session.courseId?.let { data.course(it)?.locationId }
        var updated = data.copy(bookings = data.bookings.map {
            if (it.id == booking.id) it.copy(status = BookingStatus.attended) else it
        })
        if (updated.checkIns.none { it.courseSessionId == session.id && it.memberId == member.id }) {
            updated = updated.copy(checkIns = updated.checkIns + CheckIn(
                date = at, kind = CheckInKind.course, memberId = member.id,
                locationId = locationId, operatorName = operatorName, courseSessionId = session.id
            )).log(AuditActions.CHECK_IN, "${member.fullName} • ${data.course(session.courseId)?.name ?: "Corso"}", operatorName, at)
        }
        return updated
    }
}

data class DailyRevenue(val date: Long, val amount: Double)
data class MethodTotal(val method: PaymentMethod, val amount: Double, val count: Int)
data class LocationRevenue(val id: String, val name: String, val amount: Double, val count: Int)
data class OccupancyRow(val id: String, val name: String, val booked: Int, val capacity: Int) {
    val rate: Double get() = if (capacity > 0) booked.toDouble() / capacity.toDouble() else 0.0
}

object Reporting {
    fun filtered(payments: List<Payment>, from: Long, to: Long, locationId: String?): List<Payment> =
        payments.filter { it.date >= from && it.date < to && (locationId == null || it.locationId == locationId) }

    fun total(payments: List<Payment>, from: Long, to: Long, locationId: String?): Double =
        filtered(payments, from, to, locationId).sumOf { it.amount }

    fun dailyRevenue(payments: List<Payment>, days: Int, locationId: String?, endingOn: Long = now()): List<DailyRevenue> {
        val endDate = endingOn.startOfDay().toLocalDate()
        return (days - 1 downTo 0).map { offset ->
            val dayDate = endDate.minusDays(offset.toLong())
            val day = dayDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val next = dayDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            DailyRevenue(day, filtered(payments, day, next, locationId).sumOf { it.amount })
        }
    }

    fun methodTotals(payments: List<Payment>, from: Long, to: Long, locationId: String?): List<MethodTotal> {
        val matching = filtered(payments, from, to, locationId)
        return PaymentMethod.entries.mapNotNull { method ->
            val items = matching.filter { it.method == method }
            if (items.isEmpty()) null
            else MethodTotal(method, items.sumOf { it.amount }, items.size)
        }.sortedByDescending { it.amount }
    }

    fun locationTotals(data: StoreData, from: Long, to: Long): List<LocationRevenue> =
        data.locations.mapNotNull { location ->
            val items = filtered(data.payments, from, to, location.id)
            if (items.isEmpty()) null
            else LocationRevenue(location.id, location.name, items.sumOf { it.amount }, items.size)
        }.sortedByDescending { it.amount }

    fun entryCount(checkIns: List<CheckIn>, from: Long, to: Long, locationId: String?): Int =
        checkIns.count { it.date >= from && it.date < to && (locationId == null || it.locationId == locationId) }

    fun occupancy(data: StoreData, from: Long, to: Long): List<OccupancyRow> =
        data.sessions.filter { !it.isCancelled && it.startDate >= from && it.startDate < to }
            .sortedBy { it.startDate }
            .map { session ->
                val course = data.course(session.courseId)
                val room = data.room(session.roomId)
                OccupancyRow(
                    id = session.id,
                    name = "${course?.name ?: "Corso"} • ${session.startDate.dayMonth()} ${session.startDate.shortTime()}",
                    booked = session.confirmedBookings(data.bookings).size,
                    capacity = session.effectiveCapacity(course, room)
                )
            }

    fun averageTicket(payments: List<Payment>, from: Long, to: Long, locationId: String?): Double {
        val matching = filtered(payments, from, to, locationId)
        return if (matching.isEmpty()) 0.0 else matching.sumOf { it.amount } / matching.size
    }

    fun rangePreset(preset: String, at: Long = now()): Pair<Long, Long> {
        val today = at.startOfDay()
        val zone = ZoneId.systemDefault()
        return when (preset) {
            "Oggi" -> today to today.addDays(1)
            "7 giorni" -> today.addDays(-6) to today.addDays(1)
            "Mese" -> {
                val date = at.toLocalDate()
                val start = date.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val end = date.withDayOfMonth(1).plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
                start to end
            }
            "Anno" -> {
                val date = at.toLocalDate()
                val start = LocalDate.of(date.year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
                val end = LocalDate.of(date.year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
                start to end
            }
            else -> today.addDays(-29) to today.addDays(1)
        }
    }
}

object DemoData {
    fun seed(at: Long = now()): StoreData {
        val centro = Location(
            name = "Sede Centro", address = "Via Roma 12", city = "Milano", postalCode = "20121",
            phone = "02 1234567", email = "centro@presenzepro.it", colorHex = "#0E7C6B",
            openingHours = "Lun-Ven 07:00-22:00 • Sab 09:00-18:00", singleEntryPrice = 12.0, createdAt = at
        )
        val nord = Location(
            name = "Sede Nord", address = "Corso Italia 45", city = "Monza", postalCode = "20900",
            phone = "039 7654321", email = "nord@presenzepro.it", colorHex = "#2563EB",
            openingHours = "Lun-Ven 08:00-21:00 • Sab 09:00-13:00", singleEntryPrice = 10.0, createdAt = at
        )
        val salaFunzionale = Room(name = "Sala Funzionale", capacity = 14, locationId = centro.id)
        val salaYoga = Room(name = "Sala Yoga", capacity = 18, locationId = centro.id)
        val salaCycling = Room(name = "Sala Cycling", capacity = 12, locationId = nord.id)
        val salaPilates = Room(name = "Sala Pilates", capacity = 10, locationId = nord.id)

        val marco = Instructor(firstName = "Marco", lastName = "Rossi", phone = "333 1112223", email = "marco@presenzepro.it", colorHex = "#2563EB", locationIDs = listOf(centro.id), createdAt = at)
        val giulia = Instructor(firstName = "Giulia", lastName = "Bianchi", phone = "333 2223334", email = "giulia@presenzepro.it", colorHex = "#9333EA", locationIDs = listOf(centro.id, nord.id), createdAt = at)
        val luca = Instructor(firstName = "Luca", lastName = "Verdi", phone = "333 3334445", email = "luca@presenzepro.it", colorHex = "#EA580C", locationIDs = listOf(nord.id), createdAt = at)

        val pacchetto10 = MembershipPlan(name = "Pacchetto 10 ingressi", type = PlanType.credits, price = 80.0, credits = 10, durationDays = 0, validityDays = 180, maxFreezes = 1, colorHex = "#0E7C6B", notes = "Ideale per chi si allena 2 volte a settimana.", createdAt = at)
        val pacchetto5 = MembershipPlan(name = "Pacchetto 5 ingressi", type = PlanType.credits, price = 45.0, credits = 5, durationDays = 0, validityDays = 90, maxFreezes = 0, colorHex = "#0891B2", notes = "Per iniziare senza impegno.", createdAt = at)
        val mensile = MembershipPlan(name = "Mensile Open", type = PlanType.time, price = 60.0, credits = 0, durationDays = 30, validityDays = 0, maxFreezes = 1, colorHex = "#2563EB", notes = "Accesso illimitato a tutte le sedi.", createdAt = at)
        val trimestrale = MembershipPlan(name = "Trimestrale Open", type = PlanType.time, price = 160.0, credits = 0, durationDays = 90, validityDays = 0, maxFreezes = 1, colorHex = "#9333EA", notes = "Tre mesi di accesso illimitato.", createdAt = at)

        val memberData = listOf(
            Triple("Alessandro", "Conti", "347 1001001"), Triple("Beatriz", "Santos", "347 1001002"),
            Triple("Carla", "Moretti", "347 1001003"), Triple("Davide", "Ferrari", "347 1001004"),
            Triple("Elena", "Greco", "347 1001005"), Triple("Fabio", "Lombardi", "347 1001006"),
            Triple("Giorgia", "Rizzo", "347 1001007"), Triple("Hassan", "Amrani", "347 1001008"),
            Triple("Ilaria", "Gallo", "347 1001009"), Triple("Jacopo", "Conti", "347 1001010"),
            Triple("Karim", "Ben Salah", "347 1001011"), Triple("Laura", "Esposito", "347 1001012")
        )
        val members = memberData.mapIndexed { index, (first, last, phone) ->
            Member(
                firstName = first, lastName = last, phone = phone,
                email = "${first.lowercase()}.${last.lowercase().replace(" ", "")}@email.it",
                cardCode = String.format(Locale.ITALY, "T-%04d", 1001 + index),
                isActive = true, gdprConsent = true, marketingConsent = index % 2 == 0, createdAt = at
            )
        }

        var data = StoreData(
            settings = AppSettings(
                businessName = "Presenze Pro Demo", operatorName = "Reception",
                selectedLocationId = centro.id
            ),
            locations = listOf(centro, nord),
            rooms = listOf(salaFunzionale, salaYoga, salaCycling, salaPilates),
            instructors = listOf(marco, giulia, luca),
            plans = listOf(pacchetto10, pacchetto5, mensile, trimestrale),
            members = members,
            staff = listOf(
                StaffUser(name = "Titolare Demo", role = StaffRole.owner, locationId = centro.id, createdAt = at),
                StaffUser(name = "Reception Demo", role = StaffRole.receptionist, locationId = centro.id, createdAt = at),
                StaffUser(name = "Marco Rossi", role = StaffRole.instructor, locationId = centro.id, createdAt = at)
            )
        )

        var receiptCounter = 0
        val year = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).year
        fun sell(
            data: StoreData, member: Member, plan: MembershipPlan, daysAgo: Int,
            creditsOverride: Int?, method: PaymentMethod, location: Location
        ): Pair<StoreData, Membership> {
            val start = at.addDaysKeepingTime(-daysAgo)
            val end: Long? = when (plan.type) {
                PlanType.time -> start.addDaysKeepingTime(max(plan.durationDays, 1))
                PlanType.credits -> if (plan.validityDays > 0) start.addDaysKeepingTime(plan.validityDays) else null
            }
            val membership = Membership(
                memberId = member.id, planId = plan.id, startDate = start, endDate = end,
                creditsRemaining = creditsOverride ?: if (plan.type == PlanType.credits) plan.credits else 0,
                pricePaid = plan.price, purchasedAtLocationId = location.id, graceDays = plan.graceDays, createdAt = at
            )
            receiptCounter++
            val payment = Payment(
                date = start, amount = plan.price, method = method, memberId = member.id,
                membershipId = membership.id, locationId = location.id,
                receiptNumber = String.format(Locale.ITALY, "RIC-%d-%04d", year, receiptCounter),
                kind = "membership", note = plan.name
            )
            return data.copy(memberships = data.memberships + membership, payments = data.payments + payment) to membership
        }

        val s0 = sell(data, members[0], mensile, 10, null, PaymentMethod.cash, centro)
        val m0 = s0.second; data = s0.first
        val s1 = sell(data, members[1], pacchetto10, 20, 7, PaymentMethod.card, centro)
        val m1 = s1.second; data = s1.first
        val s2 = sell(data, members[2], trimestrale, 80, null, PaymentMethod.bankTransfer, nord)
        val m2 = s2.second; data = s2.first
        data = sell(data, members[3], mensile, 40, null, PaymentMethod.cash, centro).first
        data = sell(data, members[4], pacchetto5, 50, 0, PaymentMethod.card, nord).first
        val s5 = sell(data, members[5], pacchetto10, 5, 9, PaymentMethod.cash, centro)
        val m5 = s5.second; data = s5.first
        val s6 = sell(data, members[6], mensile, 3, null, PaymentMethod.card, nord)
        val m6 = s6.second; data = s6.first
        val s7 = sell(data, members[7], trimestrale, 85, null, PaymentMethod.cash, centro)
        val m7 = s7.second; data = s7.first
        val s8 = sell(data, members[8], pacchetto5, 15, 3, PaymentMethod.card, centro)
        val m8 = s8.second; data = s8.first
        val s9 = sell(data, members[9], mensile, 25, null, PaymentMethod.cash, centro)
        val m9 = s9.second; data = s9.first
        val s11 = sell(data, members[11], mensile, 1, null, PaymentMethod.bankTransfer, nord)
        val m11 = s11.second; data = s11.first

        val active = listOf(
            Triple(members[0], m0, centro.id), Triple(members[1], m1, centro.id),
            Triple(members[2], m2, nord.id), Triple(members[5], m5, centro.id),
            Triple(members[6], m6, nord.id), Triple(members[7], m7, centro.id),
            Triple(members[8], m8, centro.id), Triple(members[9], m9, centro.id),
            Triple(members[11], m11, nord.id)
        )
        val checkIns = mutableListOf<CheckIn>()
        active.forEachIndexed { index, (member, membership, locationId) ->
            for (day in listOf(0, 1, 2, 4, 5)) {
                if ((index + day) % 2 != 0) continue
                val hour = 8 + ((index * 3 + day) % 11)
                val minute = (index * 7 + day * 5) % 60
                val stamp = at.addDaysKeepingTime(-day).withTime(hour, minute)
                if (stamp > at) continue
                checkIns.add(CheckIn(
                    date = stamp, kind = if (index % 3 == 0) CheckInKind.course else CheckInKind.membership,
                    memberId = member.id, membershipId = membership.id, locationId = locationId, operatorName = "Reception"
                ))
            }
        }
        data = data.copy(checkIns = checkIns)

        val functional = Course(name = "Functional Training", details = "Allenamento ad alta intensità a corpo libero e con piccoli attrezzi.", colorHex = "#0E7C6B", locationId = centro.id, roomId = salaFunzionale.id, instructorId = marco.id, capacity = 14, durationMinutes = 60, weekday = 2, startHour = 18, startMinute = 0, createdAt = at)
        val yoga = Course(name = "Hatha Yoga", details = "Lezione dolce per mobilità, respirazione e rilassamento.", colorHex = "#9333EA", locationId = centro.id, roomId = salaYoga.id, instructorId = giulia.id, capacity = 18, durationMinutes = 75, weekday = 3, startHour = 19, startMinute = 0, createdAt = at)
        val pilates = Course(name = "Pilates Matwork", details = "Controllo posturale e rinforzo del core.", colorHex = "#0891B2", locationId = nord.id, roomId = salaPilates.id, instructorId = giulia.id, capacity = 10, durationMinutes = 55, weekday = 4, startHour = 10, startMinute = 0, createdAt = at)
        val spinning = Course(name = "Spinning", details = "Ciclismo indoor a ritmo di musica.", colorHex = "#EA580C", locationId = nord.id, roomId = salaCycling.id, instructorId = luca.id, capacity = 12, durationMinutes = 50, weekday = 5, startHour = 18, startMinute = 30, createdAt = at)
        val ginnastica = Course(name = "Ginnastica Dolce", details = "Attività a basso impatto per tutte le età.", colorHex = "#65A30D", locationId = centro.id, roomId = salaYoga.id, instructorId = giulia.id, capacity = 18, durationMinutes = 50, weekday = 6, startHour = 10, startMinute = 30, createdAt = at)
        val courses = listOf(functional, yoga, pilates, spinning, ginnastica)
        data = data.copy(courses = courses)

        for (course in courses) {
            val generated = SchedulingOps.generateSessions(data, course, 4, at)
            data = generated.first
        }

        // Prenotazioni di esempio sulle prossime lezioni.
        for ((courseIndex, course) in courses.withIndex()) {
            val sessions = data.sessions.filter { it.courseId == course.id && it.startDate >= at.startOfDay() }
                .sortedBy { it.startDate }.take(2)
            for (session in sessions) {
                val indices = ((courseIndex * 2) until minOf(members.size, courseIndex * 2 + 5))
                for (i in indices) {
                    val member = members[i]
                    if (data.bookings.any { it.sessionId == session.id && it.memberId == member.id && it.status.isActive }) continue
                    if (SchedulingOps.memberConflict(data, member.id, session.startDate, session.endDate) != null) continue
                    data = SchedulingOps.book(data, member, session, at).first
                }
            }
        }
        return data
    }
}

package com.presenzepro.app.services

import com.presenzepro.app.app.StateStore
import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.now
import com.presenzepro.app.core.withTime
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Dati dimostrativi identici a quelli dell'app iOS (due sedi, 12 iscritti, corsi e prenotazioni). */
object SeedData {

    suspend fun seedIfNeeded(dao: AppDao, state: StateStore) {
        val settings = state.state.value
        if (!settings.demoDataEnabled || settings.demoSeedDone) return
        seedDemo(dao, state)
        state.setDemoSeedDone(true)
    }

    suspend fun seedDemo(dao: AppDao, state: StateStore) {
        val timestamp = now()

        val centro = LocationEntity(
            name = "Sede Centro",
            address = "Via Roma 12",
            city = "Milano",
            postalCode = "20121",
            phone = "02 1234567",
            email = "centro@presenzepro.it",
            colorHex = "#0E7C6B",
            openingHours = "Lun-Ven 07:00-22:00 · Sab 09:00-18:00",
            singleEntryPrice = 12.0
        )
        val nord = LocationEntity(
            name = "Sede Nord",
            address = "Corso Italia 45",
            city = "Monza",
            postalCode = "20900",
            phone = "039 7654321",
            email = "nord@presenzepro.it",
            colorHex = "#2563EB",
            openingHours = "Lun-Ven 08:00-21:00 · Sab 09:00-13:00",
            singleEntryPrice = 10.0
        )
        dao.upsertLocation(centro)
        dao.upsertLocation(nord)

        val salaFunzionale = RoomEntity(name = "Sala Funzionale", capacity = 14, locationId = centro.id)
        val salaYoga = RoomEntity(name = "Sala Yoga", capacity = 18, locationId = centro.id)
        val salaCycling = RoomEntity(name = "Sala Cycling", capacity = 12, locationId = nord.id)
        val salaPilates = RoomEntity(name = "Sala Pilates", capacity = 10, locationId = nord.id)
        dao.upsertRooms(listOf(salaFunzionale, salaYoga, salaCycling, salaPilates))

        val marco = InstructorEntity(
            firstName = "Marco", lastName = "Rossi", phone = "333 1112223",
            email = "marco@presenzepro.it", colorHex = "#2563EB", locationIDs = listOf(centro.id)
        )
        val giulia = InstructorEntity(
            firstName = "Giulia", lastName = "Bianchi", phone = "333 2223334",
            email = "giulia@presenzepro.it", colorHex = "#9333EA", locationIDs = listOf(centro.id, nord.id)
        )
        val luca = InstructorEntity(
            firstName = "Luca", lastName = "Verdi", phone = "333 3334445",
            email = "luca@presenzepro.it", colorHex = "#EA580C", locationIDs = listOf(nord.id)
        )
        dao.upsertInstructors(listOf(marco, giulia, luca))

        val pacchetto10 = MembershipPlanEntity(
            name = "Pacchetto 10 ingressi", type = PlanType.credits, price = 80.0, credits = 10,
            durationDays = 0, validityDays = 180, maxFreezes = 1, colorHex = "#0E7C6B",
            notes = "Ideale per chi si allena 2 volte a settimana."
        )
        val pacchetto5 = MembershipPlanEntity(
            name = "Pacchetto 5 ingressi", type = PlanType.credits, price = 45.0, credits = 5,
            durationDays = 0, validityDays = 90, maxFreezes = 0, colorHex = "#0891B2",
            notes = "Per iniziare senza impegno."
        )
        val mensile = MembershipPlanEntity(
            name = "Mensile Open", type = PlanType.time, price = 60.0, credits = 0,
            durationDays = 30, validityDays = 0, maxFreezes = 1, colorHex = "#2563EB",
            notes = "Accesso illimitato a tutte le sedi."
        )
        val trimestrale = MembershipPlanEntity(
            name = "Trimestrale Open", type = PlanType.time, price = 160.0, credits = 0,
            durationDays = 90, validityDays = 0, maxFreezes = 1, colorHex = "#9333EA",
            notes = "Tre mesi di accesso illimitato."
        )
        dao.upsertPlans(listOf(pacchetto10, pacchetto5, mensile, trimestrale))

        val memberData = listOf(
            Triple("Alessandro", "Conti", "347 1001001"),
            Triple("Beatriz", "Santos", "347 1001002"),
            Triple("Carla", "Moretti", "347 1001003"),
            Triple("Davide", "Ferrari", "347 1001004"),
            Triple("Elena", "Greco", "347 1001005"),
            Triple("Fabio", "Lombardi", "347 1001006"),
            Triple("Giorgia", "Rizzo", "347 1001007"),
            Triple("Hassan", "Amrani", "347 1001008"),
            Triple("Ilaria", "Gallo", "347 1001009"),
            Triple("Jacopo", "Conti", "347 1001010"),
            Triple("Karim", "Ben Salah", "347 1001011"),
            Triple("Laura", "Esposito", "347 1001012")
        )
        val members = memberData.mapIndexed { index, (first, last, phone) ->
            MemberEntity(
                firstName = first,
                lastName = last,
                phone = phone,
                email = "${first.lowercase()}.${last.lowercase().replace(" ", "")}@email.it",
                cardCode = String.format(Locale.ITALY, "T-%04d", 1001 + index),
                isActive = true,
                gdprConsent = true,
                marketingConsent = index % 2 == 0,
                createdAt = timestamp
            )
        }
        dao.upsertMembers(members)

        var receiptCounter = 0
        val year = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).year

        suspend fun sell(
            member: MemberEntity,
            plan: MembershipPlanEntity,
            daysAgo: Int,
            creditsOverride: Int?,
            method: PaymentMethod,
            location: LocationEntity
        ): MembershipEntity {
            val start = timestamp.addDaysKeepingTime(-daysAgo)
            val end: Long? = when (plan.type) {
                PlanType.time -> start.addDaysKeepingTime(maxOf(plan.durationDays, 1))
                PlanType.credits -> if (plan.validityDays > 0) start.addDaysKeepingTime(plan.validityDays) else null
            }
            val membership = MembershipEntity(
                memberId = member.id,
                planId = plan.id,
                startDate = start,
                endDate = end,
                creditsRemaining = creditsOverride ?: if (plan.type == PlanType.credits) plan.credits else 0,
                pricePaid = plan.price,
                purchasedAtLocationId = location.id,
                graceDays = plan.graceDays,
                createdAt = timestamp
            )
            dao.upsertMembership(membership)
            receiptCounter++
            val payment = PaymentEntity(
                date = start,
                amount = plan.price,
                method = method,
                memberId = member.id,
                membershipId = membership.id,
                locationId = location.id,
                receiptNumber = String.format(Locale.ITALY, "RIC-%d-%04d", year, receiptCounter),
                kind = "membership",
                note = plan.name
            )
            dao.upsertPayment(payment)
            return membership
        }

        val m0 = sell(members[0], mensile, 10, null, PaymentMethod.cash, centro)
        val m1 = sell(members[1], pacchetto10, 20, 7, PaymentMethod.card, centro)
        val m2 = sell(members[2], trimestrale, 80, null, PaymentMethod.bankTransfer, nord)
        sell(members[3], mensile, 40, null, PaymentMethod.cash, centro)
        sell(members[4], pacchetto5, 50, 0, PaymentMethod.card, nord)
        val m5 = sell(members[5], pacchetto10, 5, 9, PaymentMethod.cash, centro)
        val m6 = sell(members[6], mensile, 3, null, PaymentMethod.card, nord)
        val m7 = sell(members[7], trimestrale, 85, null, PaymentMethod.cash, centro)
        val m8 = sell(members[8], pacchetto5, 15, 3, PaymentMethod.card, centro)
        val m9 = sell(members[9], mensile, 25, null, PaymentMethod.cash, centro)
        val m11 = sell(members[11], mensile, 1, null, PaymentMethod.bankTransfer, nord)

        val activeMemberships = listOf(
            Triple(members[0], m0, centro.id),
            Triple(members[1], m1, centro.id),
            Triple(members[2], m2, nord.id),
            Triple(members[5], m5, centro.id),
            Triple(members[6], m6, nord.id),
            Triple(members[7], m7, centro.id),
            Triple(members[8], m8, centro.id),
            Triple(members[9], m9, centro.id),
            Triple(members[11], m11, nord.id)
        )

        val checkIns = mutableListOf<CheckInEntity>()
        activeMemberships.forEachIndexed { index, (member, membership, locationId) ->
            for (day in listOf(0, 1, 2, 4, 5)) {
                if ((index + day) % 2 != 0) continue
                val hour = 8 + ((index * 3 + day) % 11)
                val minute = (index * 7 + day * 5) % 60
                val stamp = timestamp.addDaysKeepingTime(-day).withTime(hour, minute)
                if (stamp > timestamp) continue
                checkIns.add(
                    CheckInEntity(
                        date = stamp,
                        kind = if (index % 3 == 0) CheckInKind.course else CheckInKind.membership,
                        memberId = member.id,
                        membershipId = membership.id,
                        locationId = locationId,
                        operatorName = "Reception"
                    )
                )
            }
        }
        dao.upsertCheckIns(checkIns)

        val functional = CourseEntity(
            name = "Functional Training",
            details = "Allenamento ad alta intensità a corpo libero e con piccoli attrezzi.",
            colorHex = "#0E7C6B", locationId = centro.id, roomId = salaFunzionale.id,
            instructorId = marco.id, capacity = 14, durationMinutes = 60,
            weekday = 2, startHour = 18, startMinute = 0, createdAt = timestamp
        )
        val yoga = CourseEntity(
            name = "Hatha Yoga",
            details = "Lezione dolce per mobilità, respirazione e rilassamento.",
            colorHex = "#9333EA", locationId = centro.id, roomId = salaYoga.id,
            instructorId = giulia.id, capacity = 18, durationMinutes = 75,
            weekday = 3, startHour = 19, startMinute = 0, createdAt = timestamp
        )
        val pilates = CourseEntity(
            name = "Pilates Matwork",
            details = "Controllo posturale e rinforzo del core.",
            colorHex = "#0891B2", locationId = nord.id, roomId = salaPilates.id,
            instructorId = giulia.id, capacity = 10, durationMinutes = 55,
            weekday = 4, startHour = 10, startMinute = 0, createdAt = timestamp
        )
        val spinning = CourseEntity(
            name = "Spinning",
            details = "Ciclismo indoor a ritmo di musica.",
            colorHex = "#EA580C", locationId = nord.id, roomId = salaCycling.id,
            instructorId = luca.id, capacity = 12, durationMinutes = 50,
            weekday = 5, startHour = 18, startMinute = 30, createdAt = timestamp
        )
        val ginnastica = CourseEntity(
            name = "Ginnastica Dolce",
            details = "Attività a basso impatto per tutte le età.",
            colorHex = "#65A30D", locationId = centro.id, roomId = salaYoga.id,
            instructorId = giulia.id, capacity = 18, durationMinutes = 50,
            weekday = 6, startHour = 10, startMinute = 30, createdAt = timestamp
        )
        val courses = listOf(functional, yoga, pilates, spinning, ginnastica)
        dao.upsertCourses(courses)

        courses.forEach { course ->
            SchedulingService.generateSessions(dao, course, weeks = 3)
        }

        val allSessions = dao.sessions()
        val bookedKeys = mutableSetOf<String>()
        courses.forEachIndexed { courseIndex, course ->
            val upcoming = allSessions
                .filter { it.courseId == course.id && !it.isCancelled && it.startDate >= timestamp }
                .sortedBy { it.startDate }
                .take(2)
            for (session in upcoming) {
                for (offset in 0 until 4) {
                    val member = members[(courseIndex * 3 + offset) % members.size]
                    if (!member.isActive) continue
                    val key = "${session.id}-${member.id}"
                    if (!bookedKeys.add(key)) continue
                    dao.upsertBooking(
                        BookingEntity(
                            createdAt = timestamp - offset * 60_000L,
                            status = BookingStatus.confirmed,
                            sessionId = session.id,
                            memberId = member.id
                        )
                    )
                }
            }
        }

        AuditService.log(
            dao,
            action = AuditActions.DEMO_DATA,
            details = "Caricamento dati dimostrativi",
            actor = "Sistema",
            at = timestamp
        )

        if (state.state.value.selectedLocationId == null) {
            state.setSelectedLocationId(centro.id)
        }
    }
}

package com.presenzepro.app.services

import com.presenzepro.app.core.now
import com.presenzepro.app.core.Fmt

import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.weekdayName
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.waitlistBookings
import java.util.Locale
import kotlin.math.roundToInt

enum class CourseExportGroup(val label: String, val fileSlug: String) {
    LOCATION("Sede", "sede"),
    DISCIPLINE("Disciplina", "disciplina"),
    INSTRUCTOR("Istruttore", "istruttore")
}

/**
 * Export Excel dell'elenco corsi raggruppato/suddiviso per sede, disciplina (nome corso)
 * o istruttore. Il foglio "Corsi" contiene una riga per corso con orari, stato,
 * prossima lezione, lezioni future, prenotati, lista d'attesa e occupazione media.
 * Il foglio "Riepilogo" aggrega i dati per gruppo scelto.
 */
object CourseExcelService {

    const val SHEET_COURSES = "Corsi"
    const val SHEET_SUMMARY = "Riepilogo"

    private val headers = listOf(
        "Sede", "Disciplina", "Istruttore", "Sala", "Giorno", "Orario", "Durata (min)", "Capienza", "Stato",
        "Prossima lezione", "Lezioni future", "Prenotati", "Lista d'attesa", "Posti disponibili totali",
        "Occupazione media (%)", "Telefono istruttore", "Email istruttore", "Note"
    )

    private data class CourseRow(
        val course: CourseEntity,
        val locationName: String,
        val discipline: String,
        val instructorName: String,
        val instructorPhone: String,
        val instructorEmail: String,
        val roomName: String,
        val upcomingSessions: Int,
        val nextLesson: String,
        val booked: Int,
        val waitlist: Int,
        val capacity: Int
    ) {
        val occupancyPercent: Int
            get() = if (capacity > 0) ((booked.toDouble() / capacity.toDouble()) * 100.0).roundToInt() else 0
        val groupKey: String get() = discipline
    }

    suspend fun export(dao: AppDao, groupBy: CourseExportGroup, at: Long = now()): ByteArray {
        val data = AppData(
            locations = dao.locations(),
            rooms = dao.rooms(),
            members = dao.members(),
            plans = dao.plans(),
            memberships = dao.memberships(),
            checkIns = dao.checkIns(),
            payments = dao.payments(),
            courses = dao.courses(),
            sessions = dao.sessions(),
            bookings = dao.bookings(),
            instructors = dao.instructors(),
            staff = dao.staff(),
            audits = dao.audits()
        )
        return export(data, groupBy, at)
    }

    fun export(data: AppData, groupBy: CourseExportGroup, at: Long = now()): ByteArray {
        val todayStart = at.startOfDay()
        val rows = data.courses.map { course ->
            val location = data.location(course.locationId)
            val room = data.room(course.roomId)
            val instructor = data.instructor(course.instructorId)
            val upcoming = data.sessions
                .filter { it.courseId == course.id && !it.isCancelled && it.startDate >= todayStart }
                .sortedBy { it.startDate }
            val booked = upcoming.sumOf { session -> session.confirmedBookings(data.bookings).size }
            val waitlist = upcoming.sumOf { session -> session.waitlistBookings(data.bookings).size }
            val capacity = upcoming.sumOf { session -> session.effectiveCapacity(course, room, data.bookings) }
            CourseRow(
                course = course,
                locationName = location?.name ?: "Tutte le sedi",
                discipline = course.name,
                instructorName = instructor?.fullName?.ifEmpty { null } ?: "Istruttore da definire",
                instructorPhone = instructor?.phone ?: "",
                instructorEmail = instructor?.email ?: "",
                roomName = room?.name ?: "Sala da definire",
                upcomingSessions = upcoming.size,
                nextLesson = upcoming.firstOrNull()?.let { "${Fmt.shortDate(it.startDate)} ${Fmt.shortTime(it.startDate)}" } ?: "",
                booked = booked,
                waitlist = waitlist,
                capacity = capacity
            )
        }

        fun groupName(row: CourseRow): String = when (groupBy) {
            CourseExportGroup.LOCATION -> row.locationName
            CourseExportGroup.DISCIPLINE -> row.discipline
            CourseExportGroup.INSTRUCTOR -> row.instructorName
        }

        val sortedRows = rows.sortedWith(
            compareBy<CourseRow> { groupName(it).lowercase(Locale.ITALIAN) }
                .thenBy { it.locationName.lowercase(Locale.ITALIAN) }
                .thenBy { it.discipline.lowercase(Locale.ITALIAN) }
                .thenBy { it.instructorName.lowercase(Locale.ITALIAN) }
                .thenBy { it.course.weekday }
                .thenBy { it.course.startHour }
                .thenBy { it.course.startMinute }
        )

        val courseSheetRows = mutableListOf<List<XlsxCell>>()
        courseSheetRows.add(headers.map { XlsxCell.Text(it) })
        for (row in sortedRows) {
            val course = row.course
            courseSheetRows.add(
                listOf(
                    XlsxCell.text(row.locationName),
                    XlsxCell.text(row.discipline),
                    XlsxCell.text(row.instructorName),
                    XlsxCell.text(row.roomName),
                    XlsxCell.text(weekdayName(course.weekday)),
                    XlsxCell.text(String.format(Locale.ITALIAN, "%02d:%02d", course.startHour, course.startMinute)),
                    XlsxCell.int(course.durationMinutes),
                    XlsxCell.int(course.capacity),
                    XlsxCell.text(if (course.isActive) "Attivo" else "Disattivo"),
                    XlsxCell.text(row.nextLesson),
                    XlsxCell.int(row.upcomingSessions),
                    XlsxCell.int(row.booked),
                    XlsxCell.int(row.waitlist),
                    XlsxCell.int(row.capacity),
                    XlsxCell.int(row.occupancyPercent),
                    XlsxCell.text(row.instructorPhone),
                    XlsxCell.text(row.instructorEmail),
                    XlsxCell.text(course.details)
                )
            )
        }

        val summaryRows = mutableListOf<List<XlsxCell>>()
        summaryRows.add(
            listOf(
                XlsxCell.Text(groupBy.label), XlsxCell.Text("Corsi"), XlsxCell.Text("Corsi attivi"),
                XlsxCell.Text("Lezioni future"), XlsxCell.Text("Prenotati"), XlsxCell.Text("Lista d'attesa"),
                XlsxCell.Text("Posti disponibili totali"), XlsxCell.Text("Occupazione media (%)"),
                XlsxCell.Text("Elenco corsi")
            )
        )
        val grouped = sortedRows.groupBy { groupName(it) }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        for ((name, groupRows) in grouped) {
            val booked = groupRows.sumOf { it.booked }
            val capacity = groupRows.sumOf { it.capacity }
            val occupancy = if (capacity > 0) ((booked.toDouble() / capacity.toDouble()) * 100.0).roundToInt() else 0
            summaryRows.add(
                listOf(
                    XlsxCell.text(name),
                    XlsxCell.int(groupRows.size),
                    XlsxCell.int(groupRows.count { it.course.isActive }),
                    XlsxCell.int(groupRows.sumOf { it.upcomingSessions }),
                    XlsxCell.int(booked),
                    XlsxCell.int(groupRows.sumOf { it.waitlist }),
                    XlsxCell.int(capacity),
                    XlsxCell.int(occupancy),
                    XlsxCell.text(groupRows.map { it.discipline }.distinct().sortedBy { it.lowercase(Locale.ITALIAN) }.joinToString("; "))
                )
            )
        }

        return XlsxWriter.write(
            listOf(
                XlsxSheet(SHEET_COURSES, courseSheetRows),
                XlsxSheet(SHEET_SUMMARY, summaryRows)
            )
        )
    }
}

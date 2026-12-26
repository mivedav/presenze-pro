package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.pc.core.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val courseDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun CoursesScreen(controller: AppController) {
    val data = controller.data
    var tab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle("Corsi e calendario", "${data.courses.size} corsi • ${data.sessions.count { !it.isCancelled }} lezioni attive") {
            FilterChip("Corsi", tab == 0) { tab = 0 }
            FilterChip("Calendario lezioni", tab == 1) { tab = 1 }
        }
        if (tab == 0) CoursesTab(controller) else SessionsTab(controller)
    }
}

@Composable
private fun CoursesTab(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Course?>(null) }
    var deleteTarget by remember { mutableStateOf<Course?>(null) }
    var generateTarget by remember { mutableStateOf<Course?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Corsi", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (data.locations.isEmpty()) {
                Text("Crea prima una sede nelle Impostazioni.", fontSize = 12.sp, color = Palette.Danger)
                Spacer(Modifier.width(10.dp))
            }
            PrimaryButton("+ Nuovo corso", { showNew = true }, enabled = data.locations.isNotEmpty())
        }
        if (data.courses.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessun corso configurato. Crea il primo corso per generare lezioni e prenotazioni.")
            }
        } else {
            data.courses.sortedWith(compareBy({ it.weekday }, { it.startHour }, { it.startMinute })).forEach { course ->
                val room = data.room(course.roomId)
                val location = data.location(course.locationId)
                val instructor = data.instructor(course.instructorId)
                val upcoming = data.sessions.filter { it.courseId == course.id && !it.isCancelled && it.startDate >= now() }
                val booked = upcoming.sumOf { it.confirmedBookings(data.bookings).size }
                PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(12.dp).background(parseColor(course.colorHex, Palette.Blue), RoundedCornerShape(6.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(course.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(8.dp))
                                    if (!course.isActive) Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
                                    else Badge("Attivo")
                                }
                                Text(
                                    "${weekdayName(course.weekday)} ${String.format(Locale.ITALY, "%02d:%02d", course.startHour, course.startMinute)} • ${course.durationMinutes} min • ${location?.name ?: "Sede mancante"} • ${room?.name ?: "Sala"} • ${instructor?.fullName ?: "Istruttore mancante"}",
                                    fontSize = 12.sp, color = Palette.TextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Capienza ${course.capacity}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text("${upcoming.size} lezioni future • $booked prenotati", fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                        }
                        if (course.details.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(course.details, fontSize = 12.sp, color = Palette.TextSecondary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryButton("Genera lezioni", { generateTarget = course }, enabled = course.isActive)
                            SecondaryButton("Modifica", { editing = course })
                            SecondaryButton(if (course.isActive) "Disattiva" else "Riattiva", {
                                controller.mutate(if (course.isActive) "Corso disattivato." else "Corso riattivato.") { d ->
                                    d.copy(courses = d.courses.map { if (it.id == course.id) it.copy(isActive = !it.isActive) else it })
                                }
                            })
                            DangerButton("Elimina", { deleteTarget = course })
                            Spacer(Modifier.weight(1f))
                            Text("${weekdayName(course.weekday)} • ${data.sessions.count { it.courseId == course.id && !it.isCancelled }} lezioni totali", fontSize = 11.sp, color = Palette.TextSecondary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        CourseDialog(initial = null, data = data, onDismiss = { showNew = false }) { course ->
            showNew = false
            controller.mutate("Corso creato.") { d ->
                d.copy(courses = d.courses + course)
            }
        }
    }
    editing?.let { course ->
        CourseDialog(initial = course, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Corso aggiornato.") { d ->
                d.copy(courses = d.courses.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    generateTarget?.let { course ->
        GenerateSessionsDialog(course = course, onDismiss = { generateTarget = null }) { weeks ->
            generateTarget = null
            var created = 0
            val ok = controller.mutate { d ->
                val freshCourse = d.courses.firstOrNull { it.id == course.id } ?: course
                val result = SchedulingOps.generateSessions(d, freshCourse, weeks)
                created = result.second
                result.first
            }
            if (ok) {
                if (created > 0) controller.showInfo("Generate $created lezioni per ${course.name}.")
                else controller.showError("Nessuna nuova lezione generata: le date sono già presenti o in conflitto con altre lezioni.")
            }
        }
    }
    deleteTarget?.let { course ->
        ConfirmDialog(
            title = "Eliminare il corso?",
            message = "Verranno eliminate ${data.sessions.count { it.courseId == course.id }} lezioni di ${course.name} e le relative prenotazioni. L'operazione non può essere annullata.",
            confirmText = "Elimina corso",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Corso eliminato.") { d ->
                    val sessionIds = d.sessions.filter { it.courseId == course.id }.map { it.id }.toSet()
                    d.copy(
                        courses = d.courses.filter { it.id != course.id },
                        sessions = d.sessions.filter { it.courseId != course.id },
                        bookings = d.bookings.filter { it.sessionId !in sessionIds }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun CourseDialog(
    initial: Course?,
    data: StoreData,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var details by remember { mutableStateOf(initial?.details ?: "") }
    var locationId by remember { mutableStateOf(initial?.locationId ?: data.settings.selectedLocationId ?: data.locations.firstOrNull()?.id) }
    var roomId by remember { mutableStateOf(initial?.roomId ?: data.rooms.firstOrNull { it.locationId == locationId }?.id) }
    var instructorId by remember { mutableStateOf(initial?.instructorId ?: data.instructors.firstOrNull()?.id) }
    var capacityText by remember { mutableStateOf((initial?.capacity ?: 12).toString()) }
    var durationText by remember { mutableStateOf((initial?.durationMinutes ?: 60).toString()) }
    var weekday by remember { mutableStateOf(initial?.weekday ?: 2) }
    var startHourText by remember { mutableStateOf((initial?.startHour ?: 18).toString()) }
    var startMinuteText by remember { mutableStateOf((initial?.startMinute ?: 0).toString()) }
    var colorText by remember { mutableStateOf(initial?.colorHex ?: "#2563EB") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    val rooms = data.rooms.filter { locationId == null || it.locationId == null || it.locationId == locationId }
    val hour = startHourText.toIntOrNull()
    val minute = startMinuteText.toIntOrNull()
    val valid = name.isNotBlank() && locationId != null && hour != null && hour in 0..23 && minute != null && minute in 0..59

    FormDialog(
        title = if (initial == null) "Nuovo corso" else "Modifica corso",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = valid,
        onConfirm = {
            if (valid) {
                val base = initial ?: Course(name = name.trim(), locationId = locationId)
                onSave(
                    base.copy(
                        name = name.trim(), details = details, colorHex = colorText.trim().ifBlank { "#2563EB" },
                        locationId = locationId, roomId = roomId, instructorId = instructorId,
                        capacity = capacityText.toIntOrZero().coerceAtLeast(1),
                        durationMinutes = durationText.toIntOrZero().coerceAtLeast(10),
                        weekday = weekday, startHour = hour ?: 18, startMinute = minute ?: 0,
                        isActive = isActive
                    )
                )
            }
        }
    ) {
        FormField("Nome corso *", name, { name = it })
        FormField("Descrizione", details, { details = it }, singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IdDropdown("Sede *", locationId, data.locations.map { it.id to it.name }, {
                locationId = it
                if (rooms.none { r -> r.id == roomId }) roomId = data.rooms.firstOrNull { r -> r.locationId == it }?.id
            }, Modifier.weight(1f))
            IdDropdown("Sala", roomId, listOf<Pair<String?, String>>(null to "Nessuna sala") + rooms.map { it.id to "${it.name} (${it.capacity})" }, { roomId = it }, Modifier.weight(1f))
        }
        IdDropdown(
            "Istruttore",
            instructorId,
            listOf<Pair<String?, String>>(null to "Nessun istruttore") + data.instructors.map { it.id to "${it.fullName}${if (it.isActive) "" else " (disattivo)"}" },
            { instructorId = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Capienza", capacityText, { capacityText = it.replace(Regex("[^0-9]"), "") }, Modifier.weight(1f))
            FormField("Durata (minuti)", durationText, { durationText = it.replace(Regex("[^0-9]"), "") }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StringDropdown("Giorno", weekdayName(weekday), (1..7).map { weekdayName(it) }, { picked -> weekday = (1..7).firstOrNull { weekdayName(it) == picked } ?: 2 }, Modifier.weight(1.3f))
            FormField("Ora (0-23)", startHourText, { startHourText = it.replace(Regex("[^0-9]"), "").take(2) }, Modifier.weight(1f))
            FormField("Minuti (0-59)", startMinuteText, { startMinuteText = it.replace(Regex("[^0-9]"), "").take(2) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FormField("Colore (hex)", colorText, { colorText = it }, Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(isActive, { isActive = it })
                Text("Corso attivo", fontSize = 12.sp)
            }
        }
        Text("Le lezioni vengono generate dal giorno della settimana e dall'orario indicati.", fontSize = 11.sp, color = Palette.TextSecondary)
    }
}

@Composable
private fun GenerateSessionsDialog(course: Course, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var weeksText by remember { mutableStateOf("4") }
    val weeks = weeksText.toIntOrNull()
    FormDialog(
        title = "Genera lezioni — ${course.name}",
        onDismiss = onDismiss,
        confirmText = "Genera",
        confirmEnabled = weeks != null && weeks in 1..52,
        onConfirm = { weeks?.let(onConfirm) },
        width = 440
    ) {
        Text(
            "Vengono create le lezioni di ${weekdayName(course.weekday)} alle ${String.format(Locale.ITALY, "%02d:%02d", course.startHour, course.startMinute)} per le prossime settimane, evitando duplicati e conflitti di sala o istruttore.",
            fontSize = 12.sp, color = Palette.TextSecondary
        )
        FormField("Numero di settimane (1-52)", weeksText, { weeksText = it.replace(Regex("[^0-9]"), "").take(2) })
    }
}

@Composable
private fun SessionsTab(controller: AppController) {
    val data = controller.data
    var period by remember { mutableStateOf("Prossime") }
    var courseFilter by remember { mutableStateOf<String?>(null) }
    var detailId by remember { mutableStateOf<String?>(null) }
    var newForCourse by remember { mutableStateOf<Course?>(null) }
    var cancelTarget by remember { mutableStateOf<CourseSession?>(null) }
    val at = now()
    val todayStart = at.startOfDay()

    val sessions = data.sessions.filter { s ->
        val matchesCourse = courseFilter == null || s.courseId == courseFilter
        val matchesPeriod = when (period) {
            "Prossime" -> !s.isCancelled && s.endDate >= at
            "Oggi" -> !s.isCancelled && s.startDate.sameDay(at)
            "Passate" -> s.endDate < at
            else -> true
        }
        matchesCourse && matchesPeriod
    }.sortedBy { it.startDate }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 12) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Prossime", "Oggi", "Passate", "Tutte").forEach { p -> FilterChip(p, period == p) { period = p } }
                Spacer(Modifier.width(8.dp))
                IdDropdown(
                    "Corso",
                    courseFilter,
                    listOf<Pair<String?, String>>(null to "Tutti i corsi") + data.courses.map { it.id to it.name },
                    { courseFilter = it },
                    Modifier.width(220.dp)
                )
                Spacer(Modifier.weight(1f))
                val bookable = data.courses.filter { it.isActive && data.locations.isNotEmpty() }
                PrimaryButton("+ Nuova lezione", { newForCourse = bookable.firstOrNull() }, enabled = bookable.isNotEmpty())
            }
        }
        if (sessions.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    when {
                        data.courses.isEmpty() -> "Nessun corso configurato. Crea un corso nella scheda Corsi."
                        else -> "Nessuna lezione nel periodo selezionato. Genera le lezioni dalla scheda Corsi o crea una lezione singola."
                    }
                )
            }
        } else {
            sessions.forEach { session ->
                val course = data.course(session.courseId)
                val room = data.room(session.roomId) ?: data.room(course?.roomId)
                val instructor = data.instructor(session.instructorId) ?: data.instructor(course?.instructorId)
                val confirmed = session.confirmedBookings(data.bookings).size
                val waitlist = session.waitlistBookings(data.bookings).size
                val capacity = session.effectiveCapacity(course, room)
                val color = parseColor(course?.colorHex ?: "#2563EB", Palette.Blue)
                val past = session.endDate < at
                PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 12) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(4.dp).height(44.dp).background(if (session.isCancelled) Palette.Border else color, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.width(150.dp)) {
                            Text(
                                "${session.startDate.shortDate()} ${session.startDate.shortTime()}",
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                color = if (past || session.isCancelled) Palette.TextSecondary else Palette.TextPrimary
                            )
                            Text("${session.startDate.shortTime()}–${session.endDate.shortTime()}", fontSize = 11.sp, color = Palette.TextSecondary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(course?.name ?: "Corso", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                if (session.isCancelled) Badge("Annullata", Palette.Danger, Palette.DangerSoft)
                                if (past && !session.isCancelled) Badge("Passata", Palette.TextSecondary, Palette.Background)
                            }
                            Text(
                                "${data.location(course?.locationId)?.name ?: "—"} • ${room?.name ?: "Sala mancante"} • ${instructor?.fullName ?: "Istruttore mancante"}",
                                fontSize = 11.sp, color = Palette.TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("$confirmed / $capacity", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (confirmed >= capacity) Palette.Warning else Palette.Primary)
                            if (waitlist > 0) Text("Lista attesa: $waitlist", fontSize = 11.sp, color = Palette.Warning)
                        }
                        Spacer(Modifier.width(12.dp))
                        SecondaryButton("Dettaglio", { detailId = session.id })
                        Spacer(Modifier.width(6.dp))
                        if (!session.isCancelled) {
                            LinkButton("Annulla", color = Palette.Danger) { cancelTarget = session }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    newForCourse?.let { initialCourse ->
        NewSessionDialog(data = data, initialCourse = initialCourse, onDismiss = { newForCourse = null }) { course, startDate, roomId, instructorId, capacity, notes ->
            newForCourse = null
            val ok = controller.mutate("Lezione creata.") { d ->
                val freshCourse = d.courses.firstOrNull { it.id == course.id } ?: course
                SchedulingOps.createSession(d, freshCourse, startDate, roomId, instructorId, capacity, notes).first
            }
            if (ok) controller.showInfo("Lezione creata per ${course.name} il ${startDate.shortDate()} alle ${startDate.shortTime()}.")
        }
    }
    detailId?.let { id ->
        val session = data.session(id)
        if (session == null) detailId = null
        else {
            SessionDetailDialog(controller = controller, session = session, onDismiss = { detailId = null })
        }
    }
    cancelTarget?.let { session ->
        val courseName = data.course(session.courseId)?.name ?: "Corso"
        ConfirmDialog(
            title = "Annullare la lezione?",
            message = "La lezione di $courseName del ${session.startDate.shortDate()} alle ${session.startDate.shortTime()} verrà annullata. Le prenotazioni esistenti restano visibili come storico.",
            confirmText = "Annulla lezione",
            destructive = true,
            onConfirm = {
                cancelTarget = null
                controller.mutate("Lezione annullata.") { d ->
                    d.copy(sessions = d.sessions.map { if (it.id == session.id) it.copy(isCancelled = true) else it })
                }
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

@Composable
private fun NewSessionDialog(
    data: StoreData,
    initialCourse: Course,
    onDismiss: () -> Unit,
    onConfirm: (Course, Long, String?, String?, Int?, String) -> Unit
) {
    var courseId by remember { mutableStateOf<String?>(initialCourse.id) }
    var dateText by remember { mutableStateOf(now().startOfDay().addDays(1).shortDate()) }
    var timeText by remember { mutableStateOf(String.format(Locale.ITALY, "%02d:%02d", initialCourse.startHour, initialCourse.startMinute)) }
    val course = data.course(courseId)
    var roomId by remember { mutableStateOf<String?>(initialCourse.roomId) }
    var instructorId by remember { mutableStateOf<String?>(initialCourse.instructorId) }
    var capacityText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    fun parseDateTime(date: String, time: String): Long? {
        return try {
            val d = LocalDate.parse(date.trim(), courseDateFormatter)
            val t = LocalTime.parse(time.trim(), timeFormatter)
            d.atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
    val start = parseDateTime(dateText, timeText)
    val rooms = data.rooms.filter { course == null || it.locationId == null || it.locationId == course.locationId }
    val duration = course?.durationMinutes ?: 60

    FormDialog(
        title = "Nuova lezione",
        onDismiss = onDismiss,
        confirmText = "Crea lezione",
        confirmEnabled = course != null && start != null,
        onConfirm = {
            if (course != null && start != null) {
                onConfirm(course, start, roomId, instructorId, capacityText.toIntOrNull(), notes.trim())
            }
        }
    ) {
        IdDropdown("Corso *", courseId, data.courses.filter { it.isActive }.map { it.id to it.name }, { id ->
            courseId = id
            data.course(id)?.let { c ->
                roomId = c.roomId
                instructorId = c.instructorId
                timeText = String.format(Locale.ITALY, "%02d:%02d", c.startHour, c.startMinute)
            }
        })
        if (course != null) {
            Text("Durata ${duration} minuti • Sede ${data.location(course.locationId)?.name ?: "—"}", fontSize = 12.sp, color = Palette.TextSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Data (gg/mm/aaaa) *", dateText, { dateText = it }, Modifier.weight(1f))
            FormField("Ora (HH:mm) *", timeText, { timeText = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IdDropdown("Sala", roomId, listOf<Pair<String?, String>>(null to "Nessuna sala") + rooms.map { it.id to it.name }, { roomId = it }, Modifier.weight(1f))
            IdDropdown("Istruttore", instructorId, listOf<Pair<String?, String>>(null to "Nessun istruttore") + data.instructors.map { it.id to it.fullName }, { instructorId = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Capienza personalizzata (opzionale)", capacityText, { capacityText = it.replace(Regex("[^0-9]"), "") }, Modifier.weight(1f))
            FormField("Note", notes, { notes = it }, Modifier.weight(1f))
        }
        if (start != null) {
            Text("Orario previsto: ${start.shortDate()} ${start.shortTime()} – ${(start + duration * 60_000L).shortTime()}", fontSize = 11.sp, color = Palette.TextSecondary)
        }
    }
}

@Composable
private fun SessionDetailDialog(controller: AppController, session: CourseSession, onDismiss: () -> Unit) {
    val data = controller.data
    val freshSession = data.session(session.id) ?: session
    val course = data.course(freshSession.courseId)
    val room = data.room(freshSession.roomId) ?: data.room(course?.roomId)
    val instructor = data.instructor(freshSession.instructorId) ?: data.instructor(course?.instructorId)
    val capacity = freshSession.effectiveCapacity(course, room)
    val bookings = data.bookings.filter { it.sessionId == freshSession.id }.sortedBy { it.createdAt }
    val confirmed = freshSession.confirmedBookings(data.bookings)
    var addMemberId by remember { mutableStateOf<String?>(null) }
    val candidates = data.members.filter { m ->
        m.isActive && bookings.none { it.memberId == m.id && it.status.isActive }
    }.sortedBy { it.lastName.lowercase() }

    FormDialog(
        title = "${course?.name ?: "Corso"} — ${freshSession.startDate.shortDate()} ${freshSession.startDate.shortTime()}",
        onDismiss = onDismiss,
        confirmText = "Chiudi",
        onConfirm = onDismiss,
        width = 680
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            LabelValue("Sede", data.location(course?.locationId)?.name ?: "—")
            LabelValue("Sala", room?.name ?: "—")
            LabelValue("Istruttore", instructor?.fullName ?: "—")
            LabelValue("Orario", "${freshSession.startDate.shortTime()}–${freshSession.endDate.shortTime()}")
            LabelValue("Prenotati", "${confirmed.size}/$capacity")
        }
        if (freshSession.isCancelled) {
            Badge("Lezione annullata", Palette.Danger, Palette.DangerSoft)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IdDropdown(
                "Aggiungi prenotazione",
                addMemberId,
                listOf<Pair<String?, String>>(null to "Seleziona iscritto…") + candidates.map { m ->
                    m.id to "${m.fullName}${if (m.cardCode.isBlank()) "" else " • ${m.cardCode}"}${if (!m.isActive) " (disattivo)" else ""}"
                },
                { addMemberId = it },
                Modifier.weight(1f)
            )
            PrimaryButton("Prenota", {
                val member = data.member(addMemberId) ?: return@PrimaryButton
                var waitlist = false
                val ok = controller.mutate { d ->
                    val freshMember = d.member(member.id) ?: member
                    val fresh = d.session(freshSession.id) ?: freshSession
                    val result = SchedulingOps.book(d, freshMember, fresh)
                    waitlist = result.second.status == BookingStatus.waitlist
                    result.first
                }
                if (ok) {
                    addMemberId = null
                    if (waitlist) controller.showInfo("${member.fullName} inserito in lista d'attesa.")
                    else controller.showInfo("${member.fullName} prenotato.")
                }
            }, enabled = addMemberId != null && !freshSession.isCancelled, modifier = Modifier.padding(top = 16.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text("Prenotazioni (${bookings.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (bookings.isEmpty()) {
            Text("Nessuna prenotazione per questa lezione.", fontSize = 12.sp, color = Palette.TextSecondary)
        }
        bookings.forEach { booking ->
            val member = data.member(booking.memberId)
            Row(
                modifier = Modifier.fillMaxWidth().border(1.dp, Palette.Border, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(member?.fullName ?: "Iscritto mancante", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        buildString {
                            append("Prenotato il ${booking.createdAt.shortDate()} ${booking.createdAt.shortTime()}")
                            if (booking.note.isNotBlank()) append(" • ${booking.note}")
                        },
                        fontSize = 10.sp, color = Palette.TextSecondary
                    )
                }
                val (fg, bg) = when (booking.status) {
                    BookingStatus.confirmed -> Palette.Primary to Palette.PrimarySoft
                    BookingStatus.waitlist -> Palette.Warning to Palette.WarningSoft
                    BookingStatus.attended -> Palette.Blue to Palette.BlueSoft
                    BookingStatus.cancelled -> Palette.Danger to Palette.DangerSoft
                    BookingStatus.noShow -> Palette.Danger to Palette.DangerSoft
                }
                Badge(booking.status.title, fg, bg)
                if (booking.status == BookingStatus.confirmed) {
                    Spacer(Modifier.width(6.dp))
                    LinkButton("Presente") {
                        controller.mutate("Presenza registrata e check-in creato.") { d ->
                            val fresh = d.bookings.firstOrNull { it.id == booking.id } ?: booking
                            SchedulingOps.markCourseAttendance(d, fresh, d.settings.operatorName)
                        }
                    }
                }
                if (booking.status.isActive) {
                    LinkButton("Annulla", color = Palette.Danger) {
                        controller.mutate("Prenotazione annullata.") { d ->
                            val fresh = d.bookings.firstOrNull { it.id == booking.id } ?: booking
                            SchedulingOps.cancelBooking(d, fresh)
                        }
                    }
                }
            }
        }
        if (freshSession.notes.isNotBlank()) {
            Text("Note: ${freshSession.notes}", fontSize = 12.sp, color = Palette.TextSecondary)
        }
    }
}

fun parseColor(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    return try {
        when (clean.length) {
            6 -> Color(0xFF000000 or clean.toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

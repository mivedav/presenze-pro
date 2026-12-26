@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.core.dayMonth
import com.presenzepro.app.core.longDate
import com.presenzepro.app.core.monthYear
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.startOfWeek
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.core.weekdayShort
import com.presenzepro.app.core.withTime
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.isFull
import com.presenzepro.app.domain.occupancyText
import com.presenzepro.app.domain.scheduleDescription
import com.presenzepro.app.domain.timeRange
import com.presenzepro.app.domain.title
import com.presenzepro.app.domain.waitlistBookings
import com.presenzepro.app.services.SchedulingService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.DangerButton
import com.presenzepro.app.ui.components.DatePickerField
import com.presenzepro.app.ui.components.DropdownField
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.InfoRow
import com.presenzepro.app.ui.components.LocationPicker
import com.presenzepro.app.ui.components.PrimaryButton
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.TimeField
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint
import java.time.Instant
import java.time.ZoneId

@Composable
fun CalendarScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    onOpenSession: (String) -> Unit,
    onManageCourses: () -> Unit
) {
    var selectedDate by remember { mutableLongStateOf(now().startOfDay()) }
    var showNewSession by remember { mutableStateOf(false) }

    val weekDays = remember(selectedDate) {
        val start = selectedDate.startOfWeek()
        (0..6).map { start + it * 24L * 60L * 60L * 1000L }.map { it.startOfDay() }
    }

    fun sessionMatchesLocation(session: CourseSessionEntity): Boolean {
        val selectedId = settings.selectedLocationId ?: return true
        return data.course(session.courseId)?.locationId == selectedId
    }

    val daySessions = data.sessions
        .filter { it.startDate.startOfDay() == selectedDate && sessionMatchesLocation(it) }
        .sortedBy { it.startDate }

    fun sessionCount(day: Long): Int = data.sessions.count {
        !it.isCancelled && it.startDate.startOfDay() == day && sessionMatchesLocation(it)
    }

    val hasActiveCourses = data.courses.any { it.isActive }

    ScreenScaffold(
        title = "Calendario",
        actions = {
            IconButton(onClick = { showNewSession = true }, enabled = hasActiveCourses) {
                Icon(Icons.Default.Add, contentDescription = "Nuova lezione", tint = if (hasActiveCourses) MaterialTheme.colorScheme.onSurface else AppTheme.secondaryText)
            }
            LocationPicker(
                selectedId = settings.selectedLocationId,
                locations = data.locations,
                onSelect = { vm.stateStore.setSelectedLocationId(it) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Intestazione settimana
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(selectedDate.monthYear(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(selectedDate.longDate(), fontSize = 12.sp, color = AppTheme.secondaryText)
                }
                IconButton(
                    onClick = { selectedDate = (selectedDate - 7 * 24L * 60L * 60L * 1000L).startOfDay() },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AppTheme.card)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Settimana precedente", modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = { selectedDate = now().startOfDay() }) {
                    Text("Oggi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.brand)
                }
                IconButton(
                    onClick = { selectedDate = (selectedDate + 7 * 24L * 60L * 60L * 1000L).startOfDay() },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AppTheme.card)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Settimana successiva", modifier = Modifier.size(18.dp))
                }
            }

            // Striscia giorni
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weekDays.forEach { day ->
                    val isSelected = day == selectedDate
                    val isToday = day == now().startOfDay()
                    val count = sessionCount(day)
                    val dayNumber = Instant.ofEpochMilli(day).atZone(ZoneId.systemDefault()).dayOfMonth
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) AppTheme.brand else AppTheme.card)
                            .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(14.dp))
                            .clickable { selectedDate = day }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            day.weekdayShort().take(3),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else AppTheme.secondaryText
                        )
                        Text(
                            "$dayNumber",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isSelected -> Color.White
                                isToday -> AppTheme.brand
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (count > 0) (if (isSelected) Color.White else AppTheme.accent) else Color.Transparent
                                )
                        )
                    }
                }
            }

            // Lezioni del giorno
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lezioni del ${selectedDate.dayMonth()}", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${daySessions.count { !it.isCancelled }}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
            }
            if (daySessions.isEmpty()) {
                AppCard {
                    EmptyState(
                        icon = Icons.Default.Event,
                        title = "Nessuna lezione",
                        message = "Non ci sono corsi in programma per questo giorno."
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    daySessions.forEach { session ->
                        SessionRow(session = session, data = data, onClick = { onOpenSession(session.id) })
                    }
                }
            }

            if (!hasActiveCourses) {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = AppTheme.brand, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nessun corso attivo", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "Crea i tuoi corsi dalla sezione Corsi in Altro, poi genera il calendario delle lezioni.",
                            fontSize = 13.sp,
                            color = AppTheme.secondaryText
                        )
                    }
                }
            }

            SecondaryButton(
                text = "Gestisci corsi e orari",
                icon = Icons.Default.FitnessCenter,
                onClick = onManageCourses
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showNewSession) {
        SessionFormDialog(
            vm = vm,
            data = data,
            settings = settings,
            defaultDate = selectedDate,
            onDismiss = { showNewSession = false }
        )
    }
}

@Composable
fun SessionRow(session: CourseSessionEntity, data: AppData, onClick: (() -> Unit)? = null) {
    val course = data.course(session.courseId)
    val room = data.room(session.roomId)
    val instructor = data.instructor(session.instructorId)
    val allBookings = data.bookings
    val full = session.isFull(course, room, allBookings)
    val waitlistCount = session.waitlistBookings(allBookings).size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.card)
            .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
            Text(session.startDate.shortTime(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(session.endDate.shortTime(), fontSize = 11.sp, color = AppTheme.secondaryText)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .width(4.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppTheme.color(course?.colorHex ?: "#0E7C6B"))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                session.title(course),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (session.isCancelled) AppTheme.secondaryText else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (session.isCancelled) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${room?.name ?: "Sala"} · ${instructor?.fullName ?: "Istruttore"}",
                fontSize = 12.sp,
                color = AppTheme.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(
                    text = "${session.occupancyText(course, room, allBookings)} posti",
                    color = if (full) AppTheme.danger else AppTheme.success
                )
                if (session.isCancelled) {
                    StatusBadge(text = "Annullata", color = Color(0xFF9CA3AF))
                } else if (waitlistCount > 0) {
                    StatusBadge(text = "Attesa $waitlistCount", color = AppTheme.warning)
                }
            }
        }
    }
}

@Composable
fun SessionFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    defaultDate: Long,
    onDismiss: () -> Unit
) {
    val activeCourses = data.courses.filter { it.isActive }
    val firstCourse = activeCourses.firstOrNull()
    var courseId by remember { mutableStateOf(firstCourse?.id) }
    var dayMillis by remember { mutableLongStateOf(defaultDate.startOfDay()) }
    var startHour by remember { mutableIntStateOf(firstCourse?.startHour ?: 18) }
    var startMinute by remember { mutableIntStateOf(firstCourse?.startMinute ?: 0) }
    var roomId by remember { mutableStateOf(firstCourse?.roomId) }
    var instructorId by remember { mutableStateOf(firstCourse?.instructorId) }
    var capacityText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedCourse = data.courses.firstOrNull { it.id == courseId }
    val startDate = dayMillis.withTime(startHour, startMinute)
    val endDate = startDate + (selectedCourse?.durationMinutes ?: 60) * 60_000L

    val availableRooms = run {
        val locId = selectedCourse?.locationId
        if (locId != null) data.rooms.filter { it.locationId == locId }.sortedBy { it.name }
        else data.rooms.sortedBy { it.name }
    }
    val availableInstructors = data.instructors.filter { instructor ->
        if (!instructor.isActive) return@filter false
        val locId = selectedCourse?.locationId
        if (locId != null) instructor.locationIDs.isEmpty() || instructor.locationIDs.contains(locId) else true
    }

    val liveConflicts = remember(startDate, endDate, roomId, instructorId, data.sessions) {
        val issues = mutableListOf<String>()
        val courseById = data.courses.associateBy { it.id }
        val instructorById = data.instructors.associateBy { it.id }
        data.sessions.forEach { session ->
            if (session.isCancelled) return@forEach
            if (!(startDate < session.endDate && endDate > session.startDate)) return@forEach
            val title = session.title(courseById[session.courseId])
            val range = session.timeRange()
            if (roomId != null && session.roomId == roomId) {
                issues.add("Sala già occupata da $title ($range).")
            }
            if (instructorId != null && session.instructorId == instructorId) {
                val name = instructorById[instructorId]?.fullName ?: "Istruttore"
                issues.add("$name è già impegnato in $title ($range).")
            }
        }
        issues
    }

    fun selectCourse(course: com.presenzepro.app.data.CourseEntity) {
        courseId = course.id
        roomId = course.roomId
        instructorId = course.instructorId
        startHour = course.startHour
        startMinute = course.startMinute
    }

    fun save() {
        val course = selectedCourse
        if (course == null) {
            errorMessage = "Seleziona un corso."
            return
        }
        val capacity = capacityText.trimmed.toIntOrNull()?.takeIf { it > 0 }
        vm.launch(
            block = {
                SchedulingService.createSession(
                    dao = vm.dao,
                    course = course,
                    startDate = startDate,
                    roomId = roomId,
                    instructorId = instructorId,
                    capacity = capacity,
                    notes = notes
                )
                vm.toast.show("Lezione creata")
                onDismiss()
            },
            onError = { errorMessage = it }
        )
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = "Nuova lezione",
            onBack = onDismiss,
            actions = {
                TextButton(onClick = { save() }, enabled = selectedCourse != null && liveConflicts.isEmpty()) {
                    Text(
                        "Crea",
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedCourse != null && liveConflicts.isEmpty()) AppTheme.brand else AppTheme.secondaryText
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Corso")
                if (activeCourses.isEmpty()) {
                    Text("Nessun corso attivo. Creane uno dalla sezione Corsi.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    DropdownField(
                        label = "Corso",
                        options = activeCourses.map { it.id to it.name },
                        selected = courseId,
                        onSelect = { id ->
                            data.courses.firstOrNull { it.id == id }?.let { selectCourse(it) }
                        }
                    )
                    selectedCourse?.let { course ->
                        Text(
                            "${course.scheduleDescription()} · ${course.durationMinutes} minuti · ${data.location(course.locationId)?.name ?: "Tutte le sedi"}",
                            fontSize = 12.sp,
                            color = AppTheme.secondaryText
                        )
                    }
                }

                FieldLabel("Data e ora")
                DatePickerField(label = "Data", millis = dayMillis, onChange = { dayMillis = it.startOfDay() })
                TimeField(label = "Inizio", hour = startHour, minute = startMinute, onChange = { h, m -> startHour = h; startMinute = m })
                if (selectedCourse != null) {
                    InfoRow(Icons.Default.Schedule, "Fine prevista", endDate.shortTime())
                }

                FieldLabel("Sala e istruttore")
                DropdownField(
                    label = "Sala",
                    options = listOf<Pair<String?, String>>(null to "Nessuna sala") + availableRooms.map { it.id to "${it.name} (cap. ${it.capacity})" },
                    selected = roomId,
                    onSelect = { roomId = it }
                )
                DropdownField(
                    label = "Istruttore",
                    options = listOf<Pair<String?, String>>(null to "Nessun istruttore") + availableInstructors.map { it.id to it.fullName },
                    selected = instructorId,
                    onSelect = { instructorId = it }
                )

                FieldLabel("Dettagli")
                OutlinedTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it.filter(Char::isDigit) },
                    label = { Text("Capienza (default: ${selectedCourse?.capacity ?: 0})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (liveConflicts.isNotEmpty()) {
                    AppCard(padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Conflitti rilevati", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.danger)
                            liveConflicts.forEach { conflict ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = AppTheme.danger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(conflict, fontSize = 13.sp, color = AppTheme.danger)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Impossibile creare la lezione",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
fun SessionDetailScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    sessionId: String,
    onBack: () -> Unit,
    onOpenMember: (String) -> Unit
) {
    val session = data.session(sessionId)
    if (session == null) {
        ScreenScaffold(title = "Dettaglio lezione", onBack = onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Lezione non trovata.", color = AppTheme.secondaryText)
            }
        }
        return
    }

    var showAddBooking by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var menuBookingId by remember { mutableStateOf<String?>(null) }

    val course = data.course(session.courseId)
    val room = data.room(session.roomId)
    val instructor = data.instructor(session.instructorId)
    val allBookings = data.bookings
    val full = session.isFull(course, room, allBookings)
    val confirmed = session.confirmedBookings(allBookings)
        .sortedBy { data.member(it.memberId)?.lastName.orEmpty() }
    val waitlisted = session.waitlistBookings(allBookings)
    val location = data.location(room?.locationId ?: course?.locationId)

    fun addBooking(member: com.presenzepro.app.data.MemberEntity) {
        vm.launch(
            block = {
                val booking = SchedulingService.book(vm.dao, member, session)
                if (booking.status == BookingStatus.waitlist) {
                    vm.toast.show("${member.fullName} aggiunto in lista d'attesa", com.presenzepro.app.domain.ToastStyle.info)
                } else {
                    vm.toast.show("Prenotazione confermata per ${member.fullName}")
                }
            },
            onError = { errorMessage = it }
        )
    }

    ScreenScaffold(title = "Dettaglio lezione", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Intestazione
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(AppTheme.color(course?.colorHex ?: "#0E7C6B"))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(session.title(course), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        if (session.isCancelled) {
                            StatusBadge(text = "Annullata", color = Color(0xFF9CA3AF))
                        } else {
                            StatusBadge(
                                text = if (full) "Completa" else "Disponibile",
                                color = if (full) AppTheme.danger else AppTheme.success
                            )
                        }
                    }
                    if (!course?.details.isNullOrEmpty()) {
                        Text(course?.details ?: "", fontSize = 13.sp, color = AppTheme.secondaryText)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.separator))
                    InfoRow(Icons.Default.CalendarMonth, "Data", session.startDate.longDate())
                    InfoRow(Icons.Default.Schedule, "Orario", session.timeRange())
                    InfoRow(Icons.Default.LocationOn, "Sede", location?.name ?: "—")
                    InfoRow(Icons.Default.MeetingRoom, "Sala", room?.name ?: "—")
                    InfoRow(Icons.Default.Person, "Istruttore", instructor?.fullName ?: "—")
                    InfoRow(
                        Icons.Default.Group,
                        "Posti occupati",
                        "${confirmed.size}/${session.effectiveCapacity(course, room, allBookings)}"
                    )
                    if (session.notes.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.separator))
                        Text(session.notes, fontSize = 13.sp, color = AppTheme.secondaryText)
                    }
                }
            }

            if (!session.isCancelled) {
                PrimaryButton(
                    text = "Prenota iscritto",
                    icon = Icons.Default.Add,
                    onClick = { showAddBooking = true }
                )
            }

            // Prenotati
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Prenotati", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    "${confirmed.size}/${session.effectiveCapacity(course, room, allBookings)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.brand
                )
            }
            AppCard(padding = 14.dp) {
                if (confirmed.isEmpty()) {
                    Text("Nessuna prenotazione per questa lezione.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        confirmed.forEach { booking ->
                            BookingRow(
                                booking = booking,
                                data = data,
                                courseColorHex = course?.colorHex ?: "#0E7C6B",
                                expanded = menuBookingId == booking.id,
                                onToggleMenu = { menuBookingId = if (menuBookingId == booking.id) null else booking.id },
                                onOpenMember = { booking.memberId?.let(onOpenMember) },
                                onAttend = {
                                    menuBookingId = null
                                    vm.launch {
                                        SchedulingService.markAttended(vm.dao, booking)
                                        vm.toast.show("Presenza registrata")
                                    }
                                },
                                onNoShow = {
                                    menuBookingId = null
                                    vm.launch {
                                        SchedulingService.markNoShow(vm.dao, booking)
                                        vm.toast.show("Assenza registrata", com.presenzepro.app.domain.ToastStyle.info)
                                    }
                                },
                                onCancel = {
                                    menuBookingId = null
                                    vm.launch {
                                        SchedulingService.cancel(vm.dao, booking)
                                        vm.toast.show("Prenotazione annullata")
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Lista d'attesa
            if (waitlisted.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lista d'attesa", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${waitlisted.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.warning)
                }
                AppCard(padding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        waitlisted.forEach { booking ->
                            BookingRow(
                                booking = booking,
                                data = data,
                                courseColorHex = course?.colorHex ?: "#0E7C6B",
                                expanded = menuBookingId == booking.id,
                                onToggleMenu = { menuBookingId = if (menuBookingId == booking.id) null else booking.id },
                                onOpenMember = { booking.memberId?.let(onOpenMember) },
                                onAttend = {},
                                onNoShow = {},
                                onCancel = {
                                    menuBookingId = null
                                    vm.launch {
                                        SchedulingService.cancel(vm.dao, booking)
                                        vm.toast.show("Prenotazione annullata")
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (!session.isCancelled) {
                DangerButton(
                    text = "Annulla lezione",
                    icon = Icons.Default.Cancel,
                    onClick = { showCancelConfirm = true }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddBooking) {
        MemberPickerDialog(
            data = data,
            title = "Prenota iscritto",
            onSelect = { member -> addBooking(member) },
            onDismiss = { showAddBooking = false }
        )
    }

    if (showCancelConfirm) {
        ConfirmDialog(
            title = "Annullare la lezione?",
            message = "Le prenotazioni esistenti resteranno visibili ma la lezione non sarà più attiva.",
            confirmText = "Annulla lezione",
            destructive = true,
            onConfirm = {
                vm.launch {
                    vm.dao.upsertSession(session.copy(isCancelled = true))
                    vm.toast.show("Lezione annullata")
                }
            },
            onDismiss = { showCancelConfirm = false }
        )
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Prenotazione non riuscita",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
private fun BookingRow(
    booking: BookingEntity,
    data: AppData,
    courseColorHex: String,
    expanded: Boolean,
    onToggleMenu: () -> Unit,
    onOpenMember: () -> Unit,
    onAttend: () -> Unit,
    onNoShow: () -> Unit,
    onCancel: () -> Unit
) {
    val member = data.member(booking.memberId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenMember),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(
            initials = member?.initials ?: "?",
            color = AppTheme.color(courseColorHex),
            size = 36.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(member?.fullName ?: "Iscritto", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(booking.status.title, fontSize = 12.sp, color = booking.status.tint)
        }
        Box {
            IconButton(onClick = onToggleMenu) {
                Icon(Icons.Default.MoreVert, contentDescription = "Azioni prenotazione", tint = AppTheme.secondaryText)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = onToggleMenu) {
                if (booking.status == BookingStatus.confirmed) {
                    DropdownMenuItem(
                        text = { Text("Segna presente") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                        onClick = onAttend
                    )
                    DropdownMenuItem(
                        text = { Text("Segna assente") },
                        leadingIcon = { Icon(Icons.Default.Close, null) },
                        onClick = onNoShow
                    )
                }
                if (booking.status == BookingStatus.confirmed || booking.status == BookingStatus.waitlist) {
                    DropdownMenuItem(
                        text = { Text("Annulla prenotazione", color = AppTheme.danger) },
                        leadingIcon = { Icon(Icons.Default.Cancel, null, tint = AppTheme.danger) },
                        onClick = onCancel
                    )
                }
            }
        }
    }
}

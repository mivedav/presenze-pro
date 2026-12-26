@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.app.ShareManager
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.core.weekdayName
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.domain.ToastStyle
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.scheduleDescription
import com.presenzepro.app.domain.upcomingSessions
import com.presenzepro.app.services.CourseExcelService
import com.presenzepro.app.services.CourseExportGroup
import com.presenzepro.app.services.SchedulingService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.ColorPalettePicker
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.DropdownField
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.MessageDialog
import com.presenzepro.app.ui.components.NavRow
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SectionTitle
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.TimeField
import com.presenzepro.app.ui.components.ToggleRow
import com.presenzepro.app.ui.theme.AppTheme

@Composable
fun MoreScreen(
    data: AppData,
    onOpen: (Screen) -> Unit
) {
    ScreenScaffold(title = "Altro") { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitle("Gestione")
            AppCard(padding = 8.dp) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    NavRow(
                        icon = Icons.Default.PieChart,
                        title = "Report e incassi",
                        subtitle = "Statistiche, export CSV e PDF",
                        onClick = { onOpen(Screen.Reports) }
                    )
                    NavRow(
                        icon = Icons.Default.CreditCard,
                        title = "Abbonamenti",
                        subtitle = "Tutti gli abbonamenti degli iscritti",
                        onClick = { onOpen(Screen.Memberships) }
                    )
                    NavRow(
                        icon = Icons.Default.FormatListBulleted,
                        title = "Listino e piani",
                        subtitle = "Piani a ingressi e a tempo",
                        onClick = { onOpen(Screen.Plans) }
                    )
                }
            }

            SectionTitle("Corsi")
            AppCard(padding = 8.dp) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    NavRow(
                        icon = Icons.Default.FitnessCenter,
                        title = "Corsi",
                        subtitle = "Orari ricorrenti e generazione lezioni",
                        onClick = { onOpen(Screen.Courses) }
                    )
                    NavRow(
                        icon = Icons.Default.Badge,
                        title = "Istruttori",
                        subtitle = "Anagrafica e sedi di attività",
                        onClick = { onOpen(Screen.Instructors) }
                    )
                }
            }

            SectionTitle("Attività")
            AppCard(padding = 8.dp) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    NavRow(
                        icon = Icons.Default.Settings,
                        title = "Impostazioni",
                        subtitle = "Sedi, staff, sicurezza, backup e dati",
                        onClick = { onOpen(Screen.Settings) }
                    )
                }
            }

            Text(
                "Tutti i dati restano sul dispositivo. Nessuna informazione viene inviata online.",
                fontSize = 12.sp,
                color = AppTheme.secondaryText
            )
        }
    }
}

// ------------------------------------------------------------------------- Corsi

@Composable
fun CoursesScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CourseEntity?>(null) }
    var deleting by remember { mutableStateOf<CourseEntity?>(null) }
    var menuCourseId by remember { mutableStateOf<String?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun exportCourses(groupBy: CourseExportGroup) {
        showExportMenu = false
        vm.launch(
            block = {
                val bytes = CourseExcelService.export(vm.dao, groupBy)
                val name = "corsi-per-${groupBy.fileSlug}-${now().shortDate().replace("/", "-")}.xlsx"
                val uri = ShareManager.writeSharedFile(context, name, bytes)
                ShareManager.shareFile(
                    context,
                    uri,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Esporta corsi Excel"
                )
                vm.toast.show("File Excel corsi pronto per la condivisione")
            },
            onError = {
                errorMessage = "Impossibile esportare i corsi: $it"
            }
        )
    }

    val courses = data.courses.sortedBy { it.name.lowercase() }

    ScreenScaffold(
        title = "Corsi",
        onBack = onBack,
        actions = {
            Box {
                IconButton(onClick = { showExportMenu = true }) {
                    Icon(Icons.Default.Share, contentDescription = "Esporta corsi Excel")
                }
                DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                    CourseExportGroup.entries.forEach { group ->
                        DropdownMenuItem(
                            text = { Text("Excel per ${group.label.lowercase()}") },
                            onClick = { exportCourses(group) }
                        )
                    }
                }
            }
            IconButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo corso")
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (courses.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.FitnessCenter,
                    title = "Nessun corso",
                    message = "Crea il primo corso con il pulsante +. Potrai generare automaticamente le lezioni in calendario.",
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(courses, key = { it.id }) { course ->
                        CourseListRow(
                            course = course,
                            data = data,
                            menuExpanded = menuCourseId == course.id,
                            onToggleMenu = { menuCourseId = if (menuCourseId == course.id) null else course.id },
                            onClick = { editing = course },
                            onGenerate = {
                                menuCourseId = null
                                vm.launch {
                                    val count = SchedulingService.generateSessions(vm.dao, course, 8)
                                    if (count > 0) vm.toast.show("$count nuove lezioni generate")
                                    else vm.toast.show("Nessuna nuova lezione da generare", ToastStyle.info)
                                }
                            },
                            onDelete = {
                                menuCourseId = null
                                deleting = course
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNew) {
        CourseFormDialog(vm, data, settings, course = null, onDismiss = { showNew = false })
    }
    editing?.let { course ->
        CourseFormDialog(vm, data, settings, course = course, onDismiss = { editing = null })
    }
    deleting?.let { course ->
        ConfirmDialog(
            title = "Eliminare il corso?",
            message = "Verranno eliminate anche tutte le lezioni e le prenotazioni collegate.",
            confirmText = "Elimina corso e lezioni",
            destructive = true,
            onConfirm = {
                vm.launch {
                    val sessionIds = data.sessionsOfCourse(course.id).map { it.id }.toSet()
                    data.bookings.filter { it.sessionId in sessionIds }.forEach { vm.dao.deleteBooking(it) }
                    data.sessionsOfCourse(course.id).forEach { vm.dao.deleteSession(it) }
                    vm.dao.deleteCourse(course)
                    vm.toast.show("Corso eliminato")
                }
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
    errorMessage?.let { message ->
        MessageDialog(
            title = "Esportazione non riuscita",
            message = message,
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
private fun CourseListRow(
    course: CourseEntity,
    data: AppData,
    menuExpanded: Boolean,
    onToggleMenu: () -> Unit,
    onClick: () -> Unit,
    onGenerate: () -> Unit,
    onDelete: () -> Unit
) {
    val location = data.location(course.locationId)
    val room = data.room(course.roomId)
    val instructor = data.instructor(course.instructorId)
    val upcoming = course.upcomingSessions(data.sessions).size
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.card)
            .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(AppTheme.color(course.colorHex))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(course.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!course.isActive) StatusBadge(text = "Disattivo", color = Color(0xFF9CA3AF))
            }
            Text(course.scheduleDescription(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.color(course.colorHex))
            Text(
                "${location?.name ?: "Tutte le sedi"} · ${room?.name ?: "Sala da definire"} · ${instructor?.fullName ?: "Istruttore da definire"}",
                fontSize = 12.sp,
                color = AppTheme.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${course.durationMinutes} min · capienza ${course.capacity} · $upcoming lezioni in programma",
                fontSize = 11.sp,
                color = AppTheme.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = onToggleMenu) {
                Icon(Icons.Default.MoreVert, contentDescription = "Azioni corso", tint = AppTheme.secondaryText)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = onToggleMenu) {
                DropdownMenuItem(
                    text = { Text("Genera lezioni") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, null) },
                    onClick = onGenerate
                )
                DropdownMenuItem(
                    text = { Text("Elimina corso", color = AppTheme.danger) },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = AppTheme.danger) },
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
fun CourseFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    course: CourseEntity?,
    onDismiss: () -> Unit
) {
    val activeLocations = data.locations.filter { it.isActive }
    var name by remember { mutableStateOf(course?.name ?: "") }
    var details by remember { mutableStateOf(course?.details ?: "") }
    var colorHex by remember { mutableStateOf(course?.colorHex ?: "#0E7C6B") }
    var locationId by remember {
        mutableStateOf(
            course?.locationId
                ?: activeLocations.firstOrNull { it.id == settings.selectedLocationId }?.id
                ?: activeLocations.firstOrNull()?.id
        )
    }
    var roomId by remember { mutableStateOf(course?.roomId) }
    var instructorId by remember { mutableStateOf(course?.instructorId) }
    var capacity by remember { mutableIntStateOf(course?.capacity ?: 12) }
    var durationMinutes by remember { mutableIntStateOf(course?.durationMinutes ?: 60) }
    var weekday by remember { mutableIntStateOf(course?.weekday ?: 2) }
    var startHour by remember { mutableIntStateOf(course?.startHour ?: 18) }
    var startMinute by remember { mutableIntStateOf(course?.startMinute ?: 0) }
    var isActive by remember { mutableStateOf(course?.isActive ?: true) }
    var generateSessions by remember { mutableStateOf(course == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val availableRooms = if (locationId != null) {
        data.rooms.filter { it.locationId == locationId }.sortedBy { it.name }
    } else {
        data.rooms.sortedBy { it.name }
    }
    val availableInstructors = data.instructors.filter { instructor ->
        if (!instructor.isActive) return@filter false
        if (locationId != null) instructor.locationIDs.isEmpty() || instructor.locationIDs.contains(locationId) else true
    }

    fun selectLocation(newId: String?) {
        locationId = newId
        val room = data.room(roomId)
        if (roomId != null && (room == null || (newId != null && room.locationId != newId))) {
            roomId = null
        }
        val instructor = data.instructor(instructorId)
        if (instructorId != null) {
            val stillAvailable = instructor != null && instructor.isActive &&
                (newId == null || instructor.locationIDs.isEmpty() || instructor.locationIDs.contains(newId))
            if (!stillAvailable) instructorId = null
        }
    }

    fun save() {
        val trimmedName = name.trimmed
        if (trimmedName.isEmpty()) {
            errorMessage = "Inserisci il nome del corso."
            return
        }
        val location = activeLocations.firstOrNull { it.id == locationId }
        val room = availableRooms.firstOrNull { it.id == roomId }
        val instructor = availableInstructors.firstOrNull { it.id == instructorId }
        val saved = course?.copy(
            name = trimmedName,
            details = details,
            colorHex = colorHex,
            locationId = location?.id,
            roomId = room?.id,
            instructorId = instructor?.id,
            capacity = capacity,
            durationMinutes = durationMinutes,
            weekday = weekday,
            startHour = startHour,
            startMinute = startMinute,
            isActive = isActive
        ) ?: CourseEntity(
            name = trimmedName,
            details = details,
            colorHex = colorHex,
            locationId = location?.id,
            roomId = room?.id,
            instructorId = instructor?.id,
            capacity = capacity,
            durationMinutes = durationMinutes,
            weekday = weekday,
            startHour = startHour,
            startMinute = startMinute,
            isActive = isActive,
            createdAt = now()
        )
        vm.launch {
            vm.dao.upsertCourse(saved)
            var generated = 0
            if (generateSessions && isActive) {
                generated = SchedulingService.generateSessions(vm.dao, saved, 8)
            }
            vm.toast.show(
                if (generated > 0) "Corso salvato · $generated lezioni generate" else "Corso salvato"
            )
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (course == null) "Nuovo corso" else "Modifica corso",
            onBack = onDismiss,
            actions = {
                TextButton(onClick = { save() }) {
                    Text("Salva", fontWeight = FontWeight.SemiBold, color = AppTheme.brand)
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
                FieldLabel("Dettagli")
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome del corso") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details, onValueChange = { details = it },
                    label = { Text("Descrizione") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
                )
                ToggleRow(title = "Corso attivo", checked = isActive, onCheckedChange = { isActive = it })

                FieldLabel("Colore")
                ColorPalettePicker(selectedHex = colorHex, onSelect = { colorHex = it })

                FieldLabel("Sede e sala")
                DropdownField(
                    label = "Sede",
                    options = listOf<Pair<String?, String>>(null to "Nessuna sede") + activeLocations.map { it.id to it.name },
                    selected = locationId,
                    onSelect = { selectLocation(it) }
                )
                DropdownField(
                    label = "Sala",
                    options = listOf<Pair<String?, String>>(null to "Sala da definire") +
                        availableRooms.map { it.id to "${it.name} (cap. ${it.capacity})" },
                    selected = roomId,
                    onSelect = { roomId = it }
                )
                DropdownField(
                    label = "Istruttore",
                    options = listOf<Pair<String?, String>>(null to "Istruttore da definire") +
                        availableInstructors.map { it.id to it.fullName },
                    selected = instructorId,
                    onSelect = { instructorId = it }
                )

                FieldLabel("Orario ricorrente")
                DropdownField(
                    label = "Giorno",
                    options = listOf(2, 3, 4, 5, 6, 7, 1).map { it.toString() to weekdayName(it) },
                    selected = weekday.toString(),
                    onSelect = { key -> key?.toIntOrNull()?.let { weekday = it } }
                )
                TimeField(label = "Inizio", hour = startHour, minute = startMinute, onChange = { h, m -> startHour = h; startMinute = m })
                StepperRow(
                    label = "Durata: $durationMinutes minuti",
                    onDecrease = { durationMinutes = (durationMinutes - 15).coerceAtLeast(15) },
                    onIncrease = { durationMinutes = (durationMinutes + 15).coerceAtMost(240) }
                )
                StepperRow(
                    label = "Capienza: $capacity posti",
                    onDecrease = { capacity = (capacity - 1).coerceAtLeast(1) },
                    onIncrease = { capacity = (capacity + 1).coerceAtMost(80) }
                )
                if (course != null) {
                    Text(
                        "Le modifiche a giorno e orario valgono per le lezioni generate da ora in poi.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }

                if (isActive) {
                    FieldLabel("Calendario")
                    ToggleRow(
                        title = "Genera lezioni per le prossime 8 settimane",
                        checked = generateSessions,
                        onCheckedChange = { generateSessions = it }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Controlla i dati",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
fun StepperRow(
    label: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppTheme.card)
            .border(1.dp, AppTheme.separator, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onDecrease) {
            Icon(Icons.Default.Remove, contentDescription = "Diminuisci", tint = AppTheme.brand)
        }
        IconButton(onClick = onIncrease) {
            Icon(Icons.Default.Add, contentDescription = "Aumenta", tint = AppTheme.brand)
        }
    }
}

// --------------------------------------------------------------------- Istruttori

@Composable
fun InstructorsScreen(
    vm: PresenzeViewModel,
    data: AppData,
    onBack: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InstructorEntity?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }

    val instructors = data.instructors.sortedBy { it.lastName.lowercase() }

    ScreenScaffold(
        title = "Istruttori",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo istruttore")
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (instructors.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.Badge,
                    title = "Nessun istruttore",
                    message = "Aggiungi gli istruttori per assegnarli ai corsi e controllarne la disponibilità.",
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(instructors, key = { it.id }) { instructor ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppTheme.card)
                                .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                                .clickable { editing = instructor }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(
                                initials = instructor.initials,
                                color = AppTheme.color(instructor.colorHex),
                                size = 42.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(instructor.fullName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    when {
                                        instructor.phone.isNotEmpty() -> instructor.phone
                                        instructor.email.isNotEmpty() -> instructor.email
                                        else -> "Nessun contatto"
                                    },
                                    fontSize = 12.sp,
                                    color = AppTheme.secondaryText
                                )
                            }
                            if (!instructor.isActive) {
                                StatusBadge(text = "Disattivo", color = Color(0xFF9CA3AF))
                            }
                            Box {
                                IconButton(onClick = { menuId = instructor.id }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Azioni istruttore", tint = AppTheme.secondaryText)
                                }
                                DropdownMenu(expanded = menuId == instructor.id, onDismissRequest = { menuId = null }) {
                                    DropdownMenuItem(
                                        text = { Text("Elimina", color = AppTheme.danger) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = AppTheme.danger) },
                                        onClick = {
                                            menuId = null
                                            vm.launch {
                                                vm.dao.deleteInstructor(instructor)
                                                vm.toast.show("Istruttore eliminato")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNew) {
        InstructorFormDialog(vm, data, instructor = null, onDismiss = { showNew = false })
    }
    editing?.let { instructor ->
        InstructorFormDialog(vm, data, instructor = instructor, onDismiss = { editing = null })
    }
}

@Composable
fun InstructorFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    instructor: InstructorEntity?,
    onDismiss: () -> Unit
) {
    var firstName by remember { mutableStateOf(instructor?.firstName ?: "") }
    var lastName by remember { mutableStateOf(instructor?.lastName ?: "") }
    var phone by remember { mutableStateOf(instructor?.phone ?: "") }
    var email by remember { mutableStateOf(instructor?.email ?: "") }
    var colorHex by remember { mutableStateOf(instructor?.colorHex ?: "#2563EB") }
    var locationIds by remember { mutableStateOf(instructor?.locationIDs ?: emptyList()) }
    var isActive by remember { mutableStateOf(instructor?.isActive ?: true) }
    var notes by remember { mutableStateOf(instructor?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun save() {
        val first = firstName.trimmed
        val last = lastName.trimmed
        if (first.isEmpty() || last.isEmpty()) {
            errorMessage = "Inserisci nome e cognome."
            return
        }
        val updated = instructor?.copy(
            firstName = first,
            lastName = last,
            phone = phone.trimmed,
            email = email.trimmed,
            colorHex = colorHex,
            locationIDs = locationIds,
            isActive = isActive,
            notes = notes
        ) ?: InstructorEntity(
            firstName = first,
            lastName = last,
            phone = phone.trimmed,
            email = email.trimmed,
            colorHex = colorHex,
            locationIDs = locationIds,
            isActive = isActive,
            notes = notes,
            createdAt = now()
        )
        vm.launch {
            vm.dao.upsertInstructor(updated)
            vm.toast.show(if (instructor == null) "Istruttore creato" else "Istruttore aggiornato")
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (instructor == null) "Nuovo istruttore" else "Modifica istruttore",
            onBack = onDismiss,
            actions = {
                TextButton(onClick = { save() }) {
                    Text("Salva", fontWeight = FontWeight.SemiBold, color = AppTheme.brand)
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FieldLabel("Anagrafica")
                OutlinedTextField(value = firstName, onValueChange = { firstName = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lastName, onValueChange = { lastName = it }, label = { Text("Cognome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, label = { Text("Telefono") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                )
                ToggleRow(title = "Istruttore attivo", checked = isActive, onCheckedChange = { isActive = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Colore")
                ColorPalettePicker(selectedHex = colorHex, onSelect = { colorHex = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Sedi di attività")
                val activeLocations = data.locations.filter { it.isActive }
                if (activeLocations.isEmpty()) {
                    Text("Nessuna sede configurata.", fontSize = 13.sp, color = AppTheme.secondaryText)
                } else {
                    activeLocations.forEach { location ->
                        ToggleRow(
                            title = location.name,
                            checked = locationIds.contains(location.id),
                            onCheckedChange = { checked ->
                                locationIds = if (checked) locationIds + location.id else locationIds - location.id
                            }
                        )
                    }
                }
                Text("Se non selezioni alcuna sede, l'istruttore è disponibile in tutte.", fontSize = 12.sp, color = AppTheme.secondaryText)

                Spacer(Modifier.height(4.dp))
                FieldLabel("Note")
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("Note interne") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Controlla i dati",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

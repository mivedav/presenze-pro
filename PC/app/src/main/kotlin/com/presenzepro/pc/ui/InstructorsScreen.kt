package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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

@Composable
fun InstructorsScreen(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Instructor?>(null) }
    var deleteTarget by remember { mutableStateOf<Instructor?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Istruttori", "${data.instructors.size} istruttori registrati") {
            PrimaryButton("+ Nuovo istruttore", { showNew = true })
        }
        val instructors = data.instructors.sortedBy { it.lastName.lowercase() }
        if (instructors.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessun istruttore registrato. Aggiungi un istruttore per assegnarlo ai corsi.")
            }
        } else {
            instructors.forEach { instructor ->
                val courses = data.courses.filter { it.instructorId == instructor.id }
                PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier.size(40.dp).background(parseColor(instructor.colorHex, Palette.Blue), CircleShape),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) { Text((instructor.firstName.take(1) + instructor.lastName.take(1)).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(instructor.fullName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                if (instructor.isActive) Badge("Attivo") else Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
                            }
                            Text(
                                listOf(
                                    instructor.phone.takeIf { it.isNotBlank() } ?: "Telefono non indicato",
                                    instructor.email.takeIf { it.isNotBlank() } ?: "Email non indicata"
                                ).joinToString(" • "),
                                fontSize = 12.sp, color = Palette.TextSecondary
                            )
                            val locations = if (instructor.locationIDs.isEmpty()) "Tutte le sedi"
                            else instructor.locationIDs.mapNotNull { data.location(it)?.name }.joinToString(", ").ifEmpty { "Tutte le sedi" }
                            Text(
                                "Sedi: $locations • ${courses.size} corsi (${courses.count { it.isActive }} attivi)",
                                fontSize = 11.sp, color = Palette.TextSecondary
                            )
                            if (instructor.notes.isNotBlank()) {
                                Text(instructor.notes, fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                        }
                        SecondaryButton("Modifica", { editing = instructor })
                        Spacer(Modifier.width(6.dp))
                        SecondaryButton(if (instructor.isActive) "Disattiva" else "Riattiva", {
                            controller.mutate(if (instructor.isActive) "Istruttore disattivato." else "Istruttore riattivato.") { d ->
                                d.copy(instructors = d.instructors.map { if (it.id == instructor.id) it.copy(isActive = !it.isActive) else it })
                            }
                        })
                        Spacer(Modifier.width(6.dp))
                        DangerButton("Elimina", { deleteTarget = instructor })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        InstructorDialog(initial = null, data = data, onDismiss = { showNew = false }) { instructor ->
            showNew = false
            controller.mutate("Istruttore aggiunto.") { d -> d.copy(instructors = d.instructors + instructor) }
        }
    }
    editing?.let { instructor ->
        InstructorDialog(initial = instructor, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Istruttore aggiornato.") { d ->
                d.copy(instructors = d.instructors.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    deleteTarget?.let { instructor ->
        val used = data.courses.count { it.instructorId == instructor.id }
        ConfirmDialog(
            title = "Eliminare l'istruttore?",
            message = if (used > 0) {
                "${instructor.fullName} è assegnato a $used corsi: l'assegnazione verrà rimossa. L'operazione non può essere annullata."
            } else {
                "Verrà eliminato ${instructor.fullName}. L'operazione non può essere annullata."
            },
            confirmText = "Elimina istruttore",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Istruttore eliminato.") { d ->
                    d.copy(
                        instructors = d.instructors.filter { it.id != instructor.id },
                        courses = d.courses.map { if (it.instructorId == instructor.id) it.copy(instructorId = null) else it },
                        sessions = d.sessions.map { if (it.instructorId == instructor.id) it.copy(instructorId = null) else it }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun InstructorDialog(
    initial: Instructor?,
    data: StoreData,
    onDismiss: () -> Unit,
    onSave: (Instructor) -> Unit
) {
    var firstName by remember { mutableStateOf(initial?.firstName ?: "") }
    var lastName by remember { mutableStateOf(initial?.lastName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: "#2563EB") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var locationIds by remember { mutableStateOf(initial?.locationIDs?.toSet() ?: emptySet()) }

    FormDialog(
        title = if (initial == null) "Nuovo istruttore" else "Modifica istruttore",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = firstName.isNotBlank() && lastName.isNotBlank(),
        onConfirm = {
            val base = initial ?: Instructor(firstName = firstName.trim(), lastName = lastName.trim())
            onSave(
                base.copy(
                    firstName = firstName.trim(), lastName = lastName.trim(),
                    phone = phone.trim(), email = email.trim(),
                    colorHex = colorHex.trim().ifBlank { "#2563EB" },
                    locationIDs = locationIds.toList(), isActive = isActive, notes = notes.trim()
                )
            )
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Nome *", firstName, { firstName = it }, Modifier.weight(1f))
            FormField("Cognome *", lastName, { lastName = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Telefono", phone, { phone = it }, Modifier.weight(1f))
            FormField("Email", email, { email = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FormField("Colore (hex)", colorHex, { colorHex = it }, Modifier.weight(1f))
            Box(modifier = Modifier.size(28.dp).background(parseColor(colorHex, Palette.Blue), CircleShape))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(isActive, { isActive = it })
                Text("Istruttore attivo", fontSize = 12.sp)
            }
        }
        FormField("Note", notes, { notes = it }, singleLine = false)
        Text("Sedi abilitate (nessuna = tutte)", fontSize = 11.sp, color = Palette.TextSecondary)
        if (data.locations.isEmpty()) {
            Text("Nessuna sede configurata.", fontSize = 12.sp, color = Palette.TextSecondary)
        }
        data.locations.forEach { location ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable {
                    locationIds = if (location.id in locationIds) locationIds - location.id else locationIds + location.id
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = location.id in locationIds,
                    onCheckedChange = { checked ->
                        locationIds = if (checked) locationIds + location.id else locationIds - location.id
                    }
                )
                Text(location.name, fontSize = 12.sp)
            }
        }
    }
}

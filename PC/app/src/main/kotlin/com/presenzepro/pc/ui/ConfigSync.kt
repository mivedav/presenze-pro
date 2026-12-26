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

@Composable
fun ExportConfigDialog(
    data: StoreData,
    onDismiss: () -> Unit,
    onExport: (Set<BackupSection>) -> Unit
) {
    var selected by remember { mutableStateOf(BackupSection.ALL) }
    val missingDeps = SectionDependencies.missingFor(selected)
    val groups = BackupSection.entries.groupBy { it.group }

    FormDialog(
        title = "Esporta configurazione JSON v${BackupService.VERSION}",
        onDismiss = onDismiss,
        confirmText = "Esporta (${selected.size} sezioni)",
        confirmEnabled = selected.isNotEmpty(),
        onConfirm = { onExport(selected) },
        width = 700
    ) {
        Text(
            "Scegli quali sezioni includere nel file. In importazione verranno sostituite solo le sezioni incluse: tutte le altre restano invariate.",
            fontSize = 12.sp, color = Palette.TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SecondaryButton("Seleziona tutte", { selected = BackupSection.ALL })
            SecondaryButton("Deseleziona tutte", { selected = emptySet() })
            SecondaryButton("Base", { selected = BackupSection.BASIC })
            SecondaryButton("Iscritti e abbonamenti", { selected = BackupSection.MEMBERS_AND_MEMBERSHIPS })
            SecondaryButton("Operatività", { selected = BackupSection.OPERATIONAL })
        }
        if (missingDeps.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().background(Palette.WarningSoft, RoundedCornerShape(8.dp))
                    .border(1.dp, Palette.Warning.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(
                    "Sezioni collegate non incluse: ${missingDeps.joinToString(", ") { it.label }}. " +
                        "Il file può essere importato solo su un computer/telefono che contiene già questi dati, oppure includendoli.",
                    fontSize = 11.sp, color = Palette.Warning
                )
                Spacer(Modifier.height(4.dp))
                LinkButton("Includi automaticamente le sezioni collegate") {
                    selected = SectionDependencies.withDependencies(selected)
                }
            }
        }
        groups.forEach { (groupName, sections) ->
            Column(modifier = Modifier.fillMaxWidth().background(Palette.Background, RoundedCornerShape(8.dp)).padding(8.dp)) {
                Text(groupName.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Palette.TextSecondary)
                sections.forEach { section ->
                    val count = data.countFor(section)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            selected = if (section in selected) selected - section else selected + section
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = section in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + section else selected - section
                            }
                        )
                        Text(section.label, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            if (section == BackupSection.SETTINGS) "Preferenze attività" else "$count voci",
                            fontSize = 11.sp, color = Palette.TextSecondary
                        )
                    }
                }
            }
        }
        if (selected.isEmpty()) {
            Text("Seleziona almeno una sezione da esportare.", fontSize = 12.sp, color = Palette.Danger)
        }
        Text("Formato file: JSON v${BackupService.VERSION} con elenco esplicito delle sezioni incluse (compatibile con Presenze Pro 1.0.4+).", fontSize = 11.sp, color = Palette.TextSecondary)
    }
}

private fun StoreData.countFor(section: BackupSection): Int = when (section) {
    BackupSection.SETTINGS -> 1
    BackupSection.LOCATIONS -> locations.size
    BackupSection.ROOMS -> rooms.size
    BackupSection.INSTRUCTORS -> instructors.size
    BackupSection.STAFF -> staff.size
    BackupSection.PLANS -> plans.size
    BackupSection.MEMBERS -> members.size
    BackupSection.MEMBERSHIPS -> memberships.size
    BackupSection.CHECK_INS -> checkIns.size
    BackupSection.PAYMENTS -> payments.size
    BackupSection.COURSES -> courses.size
    BackupSection.SESSIONS -> sessions.size
    BackupSection.BOOKINGS -> bookings.size
    BackupSection.AUDITS -> audits.size
}

@Composable
fun ImportInspectionDialog(
    inspection: ImportInspection,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    restoringBackup: Boolean = false
) {
    val preview = inspection.preview
    FormDialog(
        title = if (restoringBackup) "Ripristina backup" else "Importa configurazione",
        onDismiss = onDismiss,
        confirmText = when {
            !inspection.canImport -> "Importazione bloccata"
            preview.isPartial -> "Importa ${preview.sections.size} sezioni"
            else -> "Sostituisci configurazione"
        },
        confirmEnabled = inspection.canImport,
        onConfirm = onConfirm,
        width = 760
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge("JSON v${preview.version}")
            if (preview.isPartial) Badge("Parziale • ${preview.sections.size} sezioni", Palette.Blue, Palette.BlueSoft)
            else Badge("Completa", Palette.PrimaryDark, Palette.PrimarySoft)
            preview.exportedAt?.let { Text("Esportata il ${runCatching { it.substring(0, 10) }.getOrDefault(it)}", fontSize = 11.sp, color = Palette.TextSecondary) }
        }
        Text(preview.summaryText(), fontSize = 12.sp, color = Palette.TextPrimary)

        if (inspection.problems.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().background(Palette.DangerSoft, RoundedCornerShape(8.dp))
                    .border(1.dp, Palette.Danger.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text("Importazione bloccata", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Danger)
                Spacer(Modifier.height(4.dp))
                Text(BackupService.referenceErrorMessage(inspection.problems), fontSize = 12.sp, color = Palette.Danger)
                Spacer(Modifier.height(6.dp))
                inspection.problems.take(10).forEach { problem ->
                    Text("• $problem", fontSize = 11.sp, color = Palette.Danger)
                }
                if (inspection.problems.size > 10) {
                    Text("… e altri ${inspection.problems.size - 10} problemi.", fontSize = 11.sp, color = Palette.Danger)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Nessun dato è stato modificato. Includi le sezioni collegate nel file oppure importa su un dispositivo che contiene già i dati referenziati.",
                    fontSize = 11.sp, color = Palette.TextSecondary
                )
            }
        }

        Text("Sezioni sostituite", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        inspection.replacedDiffs.forEach { diff -> DiffRow(diff) }

        if (inspection.untouchedDiffs.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Sezioni non modificate (restano come sono ora sul computer)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.TextSecondary)
            inspection.untouchedDiffs.forEach { diff -> DiffRow(diff) }
        }

        Text(
            "Prima di importare viene creato automaticamente un backup della configurazione attuale (cartella backups). " +
                "L'importazione è atomica: in caso di errore nessun dato viene modificato.",
            fontSize = 11.sp, color = Palette.TextSecondary
        )
    }
}

@Composable
private fun DiffRow(diff: SectionDiff) {
    val changed = diff.selected && (diff.added > 0 || diff.removed > 0 || diff.changed > 0)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(8.dp).background(
                when {
                    !diff.selected -> Palette.Border
                    changed -> Palette.Warning
                    else -> Palette.Primary
                },
                RoundedCornerShape(4.dp)
            )
        )
        Spacer(Modifier.width(8.dp))
        Text(diff.section.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(170.dp))
        Text(
            diff.description(),
            fontSize = 12.sp,
            color = if (diff.selected && changed) Palette.Warning else Palette.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ConfigSyncTab(controller: AppController) {
    val data = controller.data
    var showExport by remember { mutableStateOf(false) }
    var pendingInspection by remember { mutableStateOf<ImportInspection?>(null) }
    var restoringBackup by remember { mutableStateOf(false) }
    var showDemoConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var backupTick by remember { mutableStateOf(0) }
    val backups = remember(backupTick, controller.data.audits.size) { controller.store.listBackups() }

    fun pickImport(restore: Boolean) {
        val path = FileDialogs.open(null, if (restore) "Scegli un backup da ripristinare" else "Scegli il file di configurazione JSON", ".json")
            ?: return
        try {
            val text = java.nio.file.Files.readString(path)
            controller.inspectImport(text)?.let {
                restoringBackup = restore
                pendingInspection = it
            }
        } catch (e: Exception) {
            controller.showError("Impossibile leggere il file: ${e.message}")
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Column {
                SectionTitle("Sincronizzazione configurazione telefono ↔ PC (JSON v${BackupService.VERSION})")
                Text(
                    "Esporta dal telefono (Impostazioni → Esporta configurazione) scegliendo le sezioni e importa qui il file JSON. " +
                        "Oppure esporta da questo computer e importa sul telefono. Le sezioni non incluse restano invariate; " +
                        "prima di ogni importazione viene creato un backup automatico.",
                    fontSize = 12.sp, color = Palette.TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("Esporta configurazione…", { showExport = true })
                    SecondaryButton("Importa configurazione…", { pickImport(false) })
                    Spacer(Modifier.weight(1f))
                    Text("File locale: ${controller.store.configFile}", fontSize = 11.sp, color = Palette.TextSecondary)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SecondaryButton("Apri cartella dati", { FileDialogs.openFolder(controller.store.directory) })
                    SecondaryButton("Apri cartella backup", { FileDialogs.openFolder(controller.store.backupDirectory) })
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Schema JSON v${BackupService.VERSION} • sezioni: ${BackupSection.entries.size}",
                        fontSize = 11.sp, color = Palette.TextSecondary
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PanelCard(modifier = Modifier.weight(1f), padding = 16) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Backup automatici", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        SecondaryButton("Aggiorna", { backupTick++ })
                    }
                    Text("Creati prima di importazioni, ripristini, caricamento demo e azzeramento. Vengono conservati gli ultimi 20 backup.", fontSize = 11.sp, color = Palette.TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    if (backups.isEmpty()) {
                        EmptyState("Nessun backup disponibile. Verrà creato automaticamente prima della prima importazione o modifica massiva.")
                    } else {
                        backups.take(10).forEach { backup ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(backup.name, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${backup.modifiedAt.shortDate()} ${backup.modifiedAt.shortTime()} • ${String.format(java.util.Locale.ITALY, "%.1f", backup.sizeBytes / 1024.0)} KB",
                                        fontSize = 10.sp, color = Palette.TextSecondary
                                    )
                                }
                                LinkButton("Ripristina") {
                                    try {
                                        val text = java.nio.file.Files.readString(backup.path)
                                        controller.inspectImport(text)?.let {
                                            restoringBackup = true
                                            pendingInspection = it
                                        }
                                    } catch (e: Exception) {
                                        controller.showError("Impossibile leggere il backup: ${e.message}")
                                    }
                                }
                            }
                        }
                        if (backups.size > 10) {
                            Text("Mostrati gli ultimi 10 backup su ${backups.size} totali.", fontSize = 11.sp, color = Palette.TextSecondary)
                        }
                    }
                }
            }
            PanelCard(modifier = Modifier.weight(1f), padding = 16) {
                Column {
                    SectionTitle("Dati dimostrativi e azzeramento")
                    Text("Carica un insieme di sedi, istruttori, piani, iscritti, abbonamenti, corsi, lezioni e prenotazioni di esempio per provare l'applicazione.", fontSize = 12.sp, color = Palette.TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Carica dati dimostrativi", { showDemoConfirm = true })
                        DangerButton("Azzera tutti i dati", { showClearConfirm = true })
                    }
                    Spacer(Modifier.height(12.dp))
                    SectionTitle("Stato archivio")
                    LabelValue("Percorso archivio", controller.store.configFile.toString())
                    LabelValue("Dimensione file", if (java.nio.file.Files.exists(controller.store.configFile)) "${String.format(java.util.Locale.ITALY, "%.1f", java.nio.file.Files.size(controller.store.configFile) / 1024.0)} KB" else "Non ancora creato")
                    LabelValue("Backup disponibili", backups.size.toString())
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        PanelCard(modifier = Modifier.fillMaxWidth(), padding = 16) {
            Column {
                SectionTitle("Registro attività (${data.audits.size})")
                if (data.audits.isEmpty()) {
                    Text("Nessuna attività registrata.", fontSize = 12.sp, color = Palette.TextSecondary)
                } else {
                    data.audits.sortedByDescending { it.date }.take(40).forEach { log ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${log.date.shortDate()} ${log.date.shortTime()}", fontSize = 11.sp, color = Palette.TextSecondary, modifier = Modifier.width(120.dp))
                            Text(log.action, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(190.dp))
                            Text(log.details, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(log.actor, fontSize = 11.sp, color = Palette.TextSecondary)
                        }
                    }
                    if (data.audits.size > 40) {
                        Text("Mostrate le ultime 40 voci su ${data.audits.size}.", fontSize = 11.sp, color = Palette.TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showExport) {
        ExportConfigDialog(data = data, onDismiss = { showExport = false }) { sections ->
            showExport = false
            val target = FileDialogs.save(null, "Esporta configurazione Presenze Pro", "presenze-pro-configurazione.json", ".json")
            if (target != null) controller.exportConfig(sections, target)
        }
    }
    pendingInspection?.let { inspection ->
        ImportInspectionDialog(
            inspection = inspection,
            restoringBackup = restoringBackup,
            onDismiss = { pendingInspection = null },
            onConfirm = {
                pendingInspection = null
                backupTick++
                controller.applyImport(inspection)
            }
        )
    }
    if (showDemoConfirm) {
        ConfirmDialog(
            title = "Caricare i dati dimostrativi?",
            message = "I dati attuali verranno sostituiti con sedi, istruttori, piani, iscritti, abbonamenti, corsi e lezioni di esempio. Prima viene creato un backup automatico.",
            confirmText = "Carica dati dimostrativi",
            onConfirm = { showDemoConfirm = false; controller.loadDemo(); backupTick++ },
            onDismiss = { showDemoConfirm = false }
        )
    }
    if (showClearConfirm) {
        ConfirmDialog(
            title = "Azzerare tutti i dati?",
            message = "Verranno eliminati sedi, sale, istruttori, staff, piani, iscritti, abbonamenti, ingressi, pagamenti, corsi, lezioni, prenotazioni e registro attività. Prima viene creato un backup automatico. L'operazione non è reversibile dall'app.",
            confirmText = "Azzera definitivamente",
            destructive = true,
            onConfirm = { showClearConfirm = false; controller.clearAll(); backupTick++ },
            onDismiss = { showClearConfirm = false }
        )
    }
}

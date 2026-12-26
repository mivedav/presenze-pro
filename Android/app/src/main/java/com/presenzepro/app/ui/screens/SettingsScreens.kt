@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.AppInfo
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.BiometricAuth
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.app.ShareManager
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.data.StaffUserEntity
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.StaffRole
import com.presenzepro.app.domain.ToastStyle
import com.presenzepro.app.domain.fullAddress
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.services.AuditService
import com.presenzepro.app.services.BackupPreview
import com.presenzepro.app.services.BackupSection
import com.presenzepro.app.services.BackupService
import com.presenzepro.app.services.NotificationService
import com.presenzepro.app.services.SeedData
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.ChipFilter
import com.presenzepro.app.ui.components.ColorPalettePicker
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.DropdownField
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.InfoRow
import com.presenzepro.app.ui.components.MessageDialog
import com.presenzepro.app.ui.components.NavRow
import com.presenzepro.app.ui.components.PrimaryButton
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.SectionTitle
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.ToggleRow
import com.presenzepro.app.ui.components.parseAmount
import com.presenzepro.app.ui.theme.AppTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

private fun backupTimestamp(millis: Long): String =
    DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))

internal data class PendingConfigImport(val bytes: ByteArray, val preview: BackupPreview)

@Composable
fun SettingsScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit
) {
    val context = LocalContext.current
    var businessName by remember { mutableStateOf(settings.businessName) }
    var operatorName by remember { mutableStateOf(settings.operatorName) }
    var showPinSetup by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDemoConfirm by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<PendingConfigImport?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportSections by remember { mutableStateOf(BackupSection.ALL) }
    val biometricAvailable = remember { BiometricAuth.isAvailable(context) }
    val biometryName = remember { BiometricAuth.biometryName(context) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.stateStore.setNotificationsEnabled(true)
            vm.rescheduleNotifications()
        } else {
            vm.stateStore.setNotificationsEnabled(false)
            errorMessage = "Permesso notifiche non concesso. Puoi abilitarlo dalle Impostazioni di Android."
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.launch(
                block = {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes == null) {
                        errorMessage = "Impossibile leggere il file selezionato."
                    } else {
                        pendingImport = PendingConfigImport(bytes, BackupService.preview(bytes))
                    }
                },
                onError = { errorMessage = "Configurazione non valida: $it" }
            )
        }
    }

    fun handleNotificationsToggle(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= 33 && !NotificationService.hasPermission(context)) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (NotificationService.hasPermission(context)) {
                vm.stateStore.setNotificationsEnabled(true)
                vm.rescheduleNotifications()
            } else {
                errorMessage = "Permesso notifiche non concesso. Puoi abilitarlo dalle Impostazioni di Android."
            }
        } else {
            vm.stateStore.setNotificationsEnabled(false)
            vm.cancelNotifications()
        }
    }

    ScreenScaffold(title = "Impostazioni", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Attività
            SectionTitle("Attività")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = {
                            businessName = it
                            vm.stateStore.setBusinessName(it)
                        },
                        label = { Text("Nome attività") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = {
                            operatorName = it
                            if (it.isNotBlank()) vm.stateStore.setOperatorName(it)
                        },
                        label = { Text("Operatore in turno") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Il nome viene mostrato su ricevute, report e schermata di blocco.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }
            }

            // Sedi e staff
            SectionTitle("Sedi e staff")
            AppCard(padding = 8.dp) {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    NavRow(Icons.Default.Business, "Sedi e sale", onClick = { onOpen(Screen.Locations) })
                    NavRow(Icons.Default.Person, "Staff e ruoli", onClick = { onOpen(Screen.Staff) })
                    NavRow(Icons.Default.FormatListBulleted, "Listino e piani", onClick = { onOpen(Screen.Plans) })
                    NavRow(Icons.Default.FitnessCenter, "Corsi", onClick = { onOpen(Screen.Courses) })
                    NavRow(Icons.Default.Badge, "Istruttori", onClick = { onOpen(Screen.Instructors) })
                }
            }

            // Regole check-in
            SectionTitle("Regole check-in")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleRow(
                        title = "Blocca ingressi duplicati",
                        checked = settings.blockDuplicateCheckIn,
                        onCheckedChange = { vm.stateStore.setBlockDuplicateCheckIn(it) }
                    )
                    Text(
                        "Impedisce due ingressi dello stesso iscritto nella stessa sede nello stesso giorno.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }
            }

            // Notifiche
            SectionTitle("Notifiche")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(
                        title = "Notifiche scadenze e crediti",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { handleNotificationsToggle(it) }
                    )
                    if (settings.notificationsEnabled) {
                        StepperRow(
                            label = "Preavviso scadenza: ${settings.leadDays} giorni",
                            onDecrease = {
                                vm.stateStore.setLeadDays(settings.leadDays - 1)
                                vm.rescheduleNotifications()
                            },
                            onIncrease = {
                                vm.stateStore.setLeadDays(settings.leadDays + 1)
                                vm.rescheduleNotifications()
                            }
                        )
                        StepperRow(
                            label = "Avviso crediti bassi: ${settings.lowCreditThreshold} ingressi",
                            onDecrease = {
                                vm.stateStore.setLowCreditThreshold(settings.lowCreditThreshold - 1)
                                vm.rescheduleNotifications()
                            },
                            onIncrease = {
                                vm.stateStore.setLowCreditThreshold(settings.lowCreditThreshold + 1)
                                vm.rescheduleNotifications()
                            }
                        )
                    }
                    Text(
                        "Ricevi un promemoria sul dispositivo quando un abbonamento sta per scadere o restano pochi ingressi.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }
            }

            // Sicurezza
            SectionTitle("Sicurezza")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToggleRow(
                        title = "Blocco app con PIN",
                        checked = settings.appLockEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (settings.hasPin) {
                                    vm.stateStore.setAppLockEnabled(true)
                                } else {
                                    showPinSetup = true
                                }
                            } else {
                                vm.stateStore.setAppLockEnabled(false)
                            }
                        }
                    )
                    if (settings.hasPin) {
                        SecondaryButton(
                            text = "Cambia PIN",
                            icon = Icons.Default.Lock,
                            onClick = { showPinSetup = true }
                        )
                        if (settings.appLockEnabled && biometricAvailable) {
                            ToggleRow(
                                title = "Sblocco con $biometryName",
                                checked = settings.biometricEnabled,
                                onCheckedChange = { vm.stateStore.setBiometricEnabled(it) }
                            )
                        }
                    }
                    Text(
                        "Il PIN è salvato in forma cifrata nel Keystore del dispositivo. L'app si blocca quando passa in background.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }
            }

            // Configurazione e dati
            SectionTitle("Configurazione e dati")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = "Esporta configurazione",
                        icon = Icons.Default.Upload,
                        onClick = {
                            exportSections = BackupSection.ALL
                            showExportDialog = true
                        }
                    )
                    SecondaryButton(
                        text = "Importa configurazione",
                        icon = Icons.Default.Download,
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                    )
                    SecondaryButton(
                        text = "Carica dati dimostrativi",
                        icon = Icons.Default.Star,
                        onClick = { showDemoConfirm = true }
                    )
                    SecondaryButton(
                        text = "Azzera tutti i dati",
                        icon = Icons.Default.Delete,
                        onClick = { showResetConfirm = true }
                    )
                    Text(
                        "Puoi scegliere quali sezioni esportare: nell'importazione verranno sostituite solo quelle incluse nel file, mentre le altre restano invariate. PIN, blocco app, biometria e permesso notifiche non vengono mai esportati. Conserva il file in un luogo sicuro.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                }
            }

            // Informazioni
            SectionTitle("Informazioni")
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow(Icons.Default.Info, "App", AppInfo.NAME)
                    InfoRow(Icons.Default.CheckCircle, "Versione", "${AppInfo.VERSION} (build ${AppInfo.BUILD})")
                    InfoRow(Icons.Default.CheckCircle, "Archiviazione", "Locale sul dispositivo")
                    InfoRow(Icons.Default.Lock, "Privacy", "Nessun dato inviato online")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showPinSetup) {
        PinSetupDialog(vm, onDismiss = { showPinSetup = false })
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Azzera tutti i dati?",
            message = "Verranno eliminati sedi, iscritti, abbonamenti, pagamenti, corsi e registro attività. L'operazione non è reversibile.",
            confirmText = "Azzera definitivamente",
            destructive = true,
            onConfirm = {
                vm.launch {
                    BackupService.clearAll(vm.dao)
                    vm.stateStore.setSelectedLocationId(null)
                    vm.rescheduleNotifications()
                    infoMessage = "Tutti i dati sono stati eliminati."
                }
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    if (showDemoConfirm) {
        ConfirmDialog(
            title = "Caricare i dati dimostrativi?",
            message = "I dati attuali verranno sostituiti con sedi, iscritti, abbonamenti e corsi di esempio.",
            confirmText = "Carica dati dimostrativi",
            onConfirm = {
                vm.launch {
                    BackupService.clearAll(vm.dao)
                    vm.stateStore.setSelectedLocationId(null)
                    SeedData.seedDemo(vm.dao, vm.stateStore)
                    vm.stateStore.setDemoSeedDone(true)
                    vm.rescheduleNotifications()
                    infoMessage = "Dati dimostrativi caricati."
                }
                showDemoConfirm = false
            },
            onDismiss = { showDemoConfirm = false }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Cosa vuoi esportare?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { exportSections = BackupSection.ALL }) {
                            Text("Tutto")
                        }
                        TextButton(onClick = { exportSections = BackupSection.BASIC }) {
                            Text("Base")
                        }
                        TextButton(onClick = { exportSections = BackupSection.MEMBERS_AND_MEMBERSHIPS }) {
                            Text("Iscritti e abbonamenti")
                        }
                    }
                    Column(
                        modifier = Modifier
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        BackupSection.entries.forEach { section ->
                            val checked = section in exportSections
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        exportSections = if (checked) exportSections - section else exportSections + section
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { value ->
                                        exportSections = if (value) exportSections + section else exportSections - section
                                    }
                                )
                                Text(section.label, fontSize = 14.sp)
                            }
                        }
                    }
                    Text(
                        "Le sezioni non selezionate non verranno incluse nel file e resteranno intatte durante l'importazione.",
                        fontSize = 11.sp,
                        color = AppTheme.secondaryText,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = exportSections.isNotEmpty(),
                    onClick = {
                        val selected = exportSections
                        showExportDialog = false
                        vm.launch(
                            block = {
                                val json = BackupService.exportJson(vm.dao, vm.stateStore.state.value, selected)
                                AuditService.log(
                                    vm.dao,
                                    action = AuditActions.BACKUP_EXPORT,
                                    details = "Configurazione JSON v${BackupService.VERSION} (${selected.size} sezioni)",
                                    actor = settings.operatorName
                                )
                                val stamp = backupTimestamp(now())
                                val name = "presenzepro-configurazione-$stamp.json"
                                val uri = ShareManager.writeSharedFile(context, name, json.toByteArray(Charsets.UTF_8))
                                ShareManager.shareFile(context, uri, "application/json", "Esporta configurazione")
                            },
                            onError = { errorMessage = "Impossibile creare il file di configurazione: $it" }
                        )
                    }
                ) {
                    Text("Esporta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Annulla")
                }
            }
        )
    }

    pendingImport?.let { pending ->
        ConfirmDialog(
            title = if (pending.preview.isPartial) "Importare le sezioni selezionate?" else "Importare la configurazione?",
            message = pending.preview.summaryText(),
            confirmText = if (pending.preview.isPartial) "Sostituisci sezioni e importa" else "Sostituisci e importa",
            destructive = true,
            onConfirm = {
                pendingImport = null
                vm.launch(
                    block = {
                        val result = BackupService.importData(vm.dao, pending.bytes)
                        vm.applyImportedConfiguration(result)
                        AuditService.log(
                            vm.dao,
                            action = AuditActions.BACKUP_IMPORT,
                            details = "Configurazione JSON v${pending.preview.version} (${pending.preview.sections.size} sezioni)",
                            actor = vm.stateStore.state.value.operatorName
                        )
                        if (vm.dao.locations().isEmpty()) {
                            SeedData.seedIfNeeded(vm.dao, vm.stateStore)
                        } else {
                            // Una configurazione importata sostituisce i dati: eventuali demo non vanno ricaricati.
                            vm.stateStore.setDemoSeedDone(true)
                        }
                        vm.rescheduleNotifications()
                        infoMessage = if (pending.preview.isPartial) {
                            "Sezioni importate: ${pending.preview.selectedSectionsText()}. Le altre sezioni non sono state modificate."
                        } else {
                            "Configurazione importata: ${pending.preview.locations} sedi, ${pending.preview.members} iscritti, ${pending.preview.memberships} abbonamenti."
                        }
                    },
                    onError = { errorMessage = "Importazione non riuscita: $it" }
                )
            },
            onDismiss = { pendingImport = null }
        )
    }

    infoMessage?.let { message ->
        MessageDialog(
            title = "Fatto",
            message = message,
            onDismiss = { infoMessage = null }
        )
    }
    errorMessage?.let { message ->
        MessageDialog(
            title = "Operazione non riuscita",
            message = message,
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
fun PinSetupDialog(vm: PresenzeViewModel, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun save() {
        val digits = pin.filter(Char::isDigit)
        val confirmDigits = confirmPin.filter(Char::isDigit)
        if (digits.length != 4) {
            errorText = "Il PIN deve contenere esattamente 4 cifre."
            return
        }
        if (digits != confirmDigits) {
            errorText = "I due PIN non coincidono."
            return
        }
        vm.stateStore.setPin(digits)
        vm.stateStore.setAppLockEnabled(true)
        vm.toast.show("PIN aggiornato")
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = "Imposta PIN",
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
                FieldLabel("Nuovo PIN")
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                    label = { Text("PIN di 4 cifre") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(4) },
                    label = { Text("Conferma PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Il PIN viene richiesto all'apertura dell'app e al ritorno dal background.",
                    fontSize = 12.sp,
                    color = AppTheme.secondaryText
                )
                errorText?.let { message ->
                    Text(message, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.danger)
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = "Salva PIN", onClick = { save() })
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// -------------------------------------------------------------------- Sedi e sale

@Composable
fun LocationsScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LocationEntity?>(null) }
    var deleting by remember { mutableStateOf<LocationEntity?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }

    val locations = data.locations.sortedBy { it.name.lowercase() }

    ScreenScaffold(
        title = "Sedi e sale",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nuova sede")
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (locations.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.Business,
                    title = "Nessuna sede",
                    message = "Aggiungi la prima sede con il pulsante +.",
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(locations, key = { it.id }) { location ->
                        val color = AppTheme.color(location.colorHex)
                        val roomsCount = data.rooms.count { it.locationId == location.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppTheme.card)
                                .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                                .clickable { editing = location }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(color.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Business, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(location.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!location.isActive) StatusBadge(text = "Disattivata", color = Color(0xFF9CA3AF))
                                }
                                if (location.fullAddress.isNotEmpty()) {
                                    Text(location.fullAddress, fontSize = 12.sp, color = AppTheme.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    "$roomsCount sale · ingresso ${location.singleEntryPrice.euro()}",
                                    fontSize = 11.sp,
                                    color = AppTheme.secondaryText
                                )
                            }
                            Box {
                                IconButton(onClick = { menuId = location.id }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Azioni sede", tint = AppTheme.secondaryText)
                                }
                                DropdownMenu(expanded = menuId == location.id, onDismissRequest = { menuId = null }) {
                                    DropdownMenuItem(
                                        text = { Text("Elimina", color = AppTheme.danger) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = AppTheme.danger) },
                                        onClick = {
                                            menuId = null
                                            deleting = location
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
        LocationFormDialog(vm, data, settings, location = null, onDismiss = { showNew = false })
    }
    editing?.let { location ->
        LocationFormDialog(vm, data, settings, location = location, onDismiss = { editing = null })
    }
    deleting?.let { location ->
        ConfirmDialog(
            title = "Eliminare la sede?",
            message = "Verranno eliminate anche le sale collegate. Iscritti e abbonamenti restano archiviati.",
            confirmText = "Elimina sede e sale",
            destructive = true,
            onConfirm = {
                vm.launch {
                    if (vm.stateStore.state.value.selectedLocationId == location.id) {
                        vm.stateStore.setSelectedLocationId(null)
                    }
                    data.rooms.filter { it.locationId == location.id }.forEach { vm.dao.deleteRoom(it) }
                    vm.dao.deleteLocation(location)
                    vm.toast.show("Sede eliminata")
                }
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

private data class RoomDraft(val id: String, val name: String, val capacity: Int)

@Composable
fun LocationFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    location: LocationEntity?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(location?.name ?: "") }
    var address by remember { mutableStateOf(location?.address ?: "") }
    var city by remember { mutableStateOf(location?.city ?: "") }
    var postalCode by remember { mutableStateOf(location?.postalCode ?: "") }
    var phone by remember { mutableStateOf(location?.phone ?: "") }
    var email by remember { mutableStateOf(location?.email ?: "") }
    var openingHours by remember { mutableStateOf(location?.openingHours ?: "Lun-Ven 07:00-22:00") }
    var priceText by remember { mutableStateOf((location?.singleEntryPrice ?: 10.0).toString()) }
    var colorHex by remember { mutableStateOf(location?.colorHex ?: "#0E7C6B") }
    var isActive by remember { mutableStateOf(location?.isActive ?: true) }
    var rooms by remember {
        mutableStateOf(
            data.rooms.filter { it.locationId == location?.id }
                .map { RoomDraft(it.id, it.name, it.capacity) }
        )
    }
    var newRoomName by remember { mutableStateOf("") }
    var newRoomCapacity by remember { mutableIntStateOf(12) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun addRoom() {
        val trimmed = newRoomName.trimmed
        if (trimmed.isEmpty()) return
        rooms = rooms + RoomDraft(UUID.randomUUID().toString(), trimmed, newRoomCapacity)
        newRoomName = ""
        newRoomCapacity = 12
    }

    fun save() {
        val trimmedName = name.trimmed
        if (trimmedName.isEmpty()) {
            errorMessage = "Inserisci il nome della sede."
            return
        }
        val price = parseAmount(priceText)
        if (price < 0) {
            errorMessage = "Il prezzo dell'ingresso non può essere negativo."
            return
        }
        val saved = location?.copy(
            name = trimmedName,
            address = address.trimmed,
            city = city.trimmed,
            postalCode = postalCode.trimmed,
            phone = phone.trimmed,
            email = email.trimmed,
            openingHours = openingHours,
            singleEntryPrice = price,
            colorHex = colorHex,
            isActive = isActive
        ) ?: LocationEntity(
            name = trimmedName,
            address = address.trimmed,
            city = city.trimmed,
            postalCode = postalCode.trimmed,
            phone = phone.trimmed,
            email = email.trimmed,
            colorHex = colorHex,
            openingHours = openingHours,
            singleEntryPrice = price,
            isActive = isActive,
            createdAt = now()
        )
        val existingRooms = data.rooms.filter { it.locationId == saved.id }
        vm.launch {
            vm.dao.upsertLocation(saved)
            val draftIds = rooms.map { it.id }.toSet()
            existingRooms.filter { it.id !in draftIds }.forEach { vm.dao.deleteRoom(it) }
            rooms.forEach { draft ->
                val existing = existingRooms.firstOrNull { it.id == draft.id }
                if (existing != null) {
                    vm.dao.upsertRoom(existing.copy(name = draft.name, capacity = draft.capacity))
                } else {
                    vm.dao.upsertRoom(RoomEntity(id = draft.id, name = draft.name, capacity = draft.capacity, locationId = saved.id))
                }
            }
            AuditService.log(
                vm.dao,
                action = if (location == null) "Nuova sede" else "Modifica sede",
                details = trimmedName,
                actor = settings.operatorName
            )
            vm.toast.show(if (location == null) "Sede creata" else "Sede aggiornata")
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (location == null) "Nuova sede" else "Modifica sede",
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
                FieldLabel("Sede")
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome sede") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ToggleRow(title = "Sede attiva", checked = isActive, onCheckedChange = { isActive = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Indirizzo e contatti")
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Indirizzo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Città") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = postalCode, onValueChange = { postalCode = it }, label = { Text("CAP") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, label = { Text("Telefono") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = openingHours, onValueChange = { openingHours = it }, label = { Text("Orari di apertura") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Spacer(Modifier.height(4.dp))
                FieldLabel("Tariffe")
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Ingresso singolo (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
                FieldLabel("Colore")
                ColorPalettePicker(selectedHex = colorHex, onSelect = { colorHex = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Sale")
                if (rooms.isEmpty()) {
                    Text("Nessuna sala configurata.", fontSize = 13.sp, color = AppTheme.secondaryText)
                } else {
                    rooms.forEach { room ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppTheme.card)
                                .border(1.dp, AppTheme.separator, RoundedCornerShape(12.dp))
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(room.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${room.capacity} posti", fontSize = 12.sp, color = AppTheme.secondaryText)
                            IconButton(onClick = { rooms = rooms.filterNot { it.id == room.id } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Rimuovi sala", tint = AppTheme.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRoomName,
                        onValueChange = { newRoomName = it },
                        label = { Text("Nuova sala") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { addRoom() }, enabled = newRoomName.trimmed.isNotEmpty()) {
                        Text("Aggiungi", fontWeight = FontWeight.SemiBold)
                    }
                }
                StepperRow(
                    label = "Posti nuova sala: $newRoomCapacity",
                    onDecrease = { newRoomCapacity = (newRoomCapacity - 1).coerceAtLeast(1) },
                    onIncrease = { newRoomCapacity = (newRoomCapacity + 1).coerceAtMost(100) }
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

// ------------------------------------------------------------------------- Staff

@Composable
fun StaffScreen(
    vm: PresenzeViewModel,
    data: AppData,
    onBack: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<StaffUserEntity?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }

    val staff = data.staff.sortedBy { it.name.lowercase() }

    fun locationName(id: String?): String =
        if (id == null) "Tutte le sedi" else data.location(id)?.name ?: "Sede"

    ScreenScaffold(
        title = "Staff e ruoli",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo membro staff")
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
            if (staff.isEmpty()) {
                AppCard {
                    EmptyState(
                        icon = Icons.Default.Person,
                        title = "Nessun membro staff",
                        message = "Aggiungi le persone che lavorano in reception e in sala con il pulsante +."
                    )
                }
            } else {
                staff.forEach { user ->
                    val roleIcon = when (user.role) {
                        StaffRole.owner -> Icons.Default.Star
                        StaffRole.receptionist -> Icons.Default.Person
                        StaffRole.instructor -> Icons.Default.Badge
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AppTheme.card)
                            .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                            .clickable { editing = user }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(AppTheme.brand.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(roleIcon, contentDescription = null, tint = AppTheme.brand, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(user.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${user.role.title} · ${locationName(user.locationId)}",
                                fontSize = 12.sp,
                                color = AppTheme.secondaryText
                            )
                        }
                        if (!user.isActive) StatusBadge(text = "Disattivo", color = Color(0xFF9CA3AF))
                        Box {
                            IconButton(onClick = { menuId = user.id }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Azioni staff", tint = AppTheme.secondaryText)
                            }
                            DropdownMenu(expanded = menuId == user.id, onDismissRequest = { menuId = null }) {
                                DropdownMenuItem(
                                    text = { Text("Elimina", color = AppTheme.danger) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = AppTheme.danger) },
                                    onClick = {
                                        menuId = null
                                        vm.launch {
                                            vm.dao.deleteStaff(user)
                                            vm.toast.show("Membro dello staff eliminato")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Text(
                "I ruoli servono a organizzare chi lavora in reception e in sala. L'accesso all'app è protetto dal PIN o dal blocco biometrico del dispositivo.",
                fontSize = 12.sp,
                color = AppTheme.secondaryText
            )
        }
    }

    if (showNew) {
        StaffFormDialog(vm, data, user = null, onDismiss = { showNew = false })
    }
    editing?.let { user ->
        StaffFormDialog(vm, data, user = user, onDismiss = { editing = null })
    }
}

@Composable
fun StaffFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    user: StaffUserEntity?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(user?.name ?: "") }
    var role by remember { mutableStateOf(user?.role ?: StaffRole.receptionist) }
    var locationId by remember { mutableStateOf(user?.locationId) }
    var isActive by remember { mutableStateOf(user?.isActive ?: true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun save() {
        val trimmed = name.trimmed
        if (trimmed.isEmpty()) {
            errorMessage = "Inserisci il nome."
            return
        }
        val updated = user?.copy(
            name = trimmed,
            role = role,
            locationId = locationId,
            isActive = isActive
        ) ?: StaffUserEntity(
            name = trimmed,
            role = role,
            locationId = locationId,
            isActive = isActive,
            createdAt = now()
        )
        vm.launch {
            vm.dao.upsertStaff(updated)
            vm.toast.show(if (user == null) "Staff aggiunto" else "Staff aggiornato")
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (user == null) "Nuovo membro staff" else "Modifica staff",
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
                FieldLabel("Persona")
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome e cognome") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                FieldLabel("Ruolo")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffRole.entries.forEach { item ->
                        ChipFilter(title = item.title, selected = role == item, onClick = { role = item })
                    }
                }
                DropdownField(
                    label = "Sede principale",
                    options = listOf<Pair<String?, String>>(null to "Tutte le sedi") +
                        data.locations.map { it.id to it.name },
                    selected = locationId,
                    onSelect = { locationId = it }
                )
                ToggleRow(title = "Attivo", checked = isActive, onCheckedChange = { isActive = it })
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

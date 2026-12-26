@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ConfirmationNumber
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.app.QrService
import com.presenzepro.app.app.ShareManager
import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.canFreeze
import com.presenzepro.app.domain.creditsDescription
import com.presenzepro.app.domain.details
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.fullAddress
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import com.presenzepro.app.domain.kindDescription
import com.presenzepro.app.domain.planName
import com.presenzepro.app.domain.status
import com.presenzepro.app.domain.timeRange
import com.presenzepro.app.domain.title
import com.presenzepro.app.services.AuditService
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.MemberExcelService
import com.presenzepro.app.services.PdfService
import com.presenzepro.app.services.ReceiptService
import com.presenzepro.app.services.SchedulingService
import com.presenzepro.app.services.SubscriptionService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.ChipFilter
import com.presenzepro.app.ui.components.ChipRow
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.DangerButton
import com.presenzepro.app.ui.components.DatePickerField
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.InfoRow
import com.presenzepro.app.ui.components.MessageDialog
import com.presenzepro.app.ui.components.PrimaryButton
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SearchField
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.SectionTitle
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.ToggleRow
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint

private enum class MemberFilter(val title: String) {
    all("Tutti"),
    active("Attivi"),
    expiring("In scadenza"),
    withoutMembership("Senza abbonamento")
}

@Composable
fun MembersScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    onOpenMember: (String) -> Unit,
    onNewMember: () -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MemberFilter.all) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var errorTitle by remember { mutableStateOf("Operazione non riuscita") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.launch(
                block = {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes == null) {
                        errorTitle = "Importazione non riuscita"
                        errorMessage = "Impossibile leggere il file selezionato."
                    } else {
                        pendingImportBytes = bytes
                    }
                },
                onError = {
                    errorTitle = "Importazione non riuscita"
                    errorMessage = "Impossibile leggere il file selezionato: $it"
                }
            )
        }
    }

    fun exportMembers() {
        vm.launch(
            block = {
                val bytes = MemberExcelService.export(vm.dao)
                val name = "iscritti-${now().shortDate().replace("/", "-")}.xlsx"
                val uri = ShareManager.writeSharedFile(context, name, bytes)
                ShareManager.shareFile(
                    context,
                    uri,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Esporta iscritti Excel"
                )
                vm.toast.show("File Excel iscritti pronto per la condivisione")
            },
            onError = {
                errorTitle = "Esportazione non riuscita"
                errorMessage = "Impossibile esportare gli iscritti: $it"
            }
        )
    }

    fun confirmImport() {
        val bytes = pendingImportBytes ?: return
        pendingImportBytes = null
        vm.launch(
            block = {
                val result = MemberExcelService.import(vm.dao, bytes, actor = settings.operatorName)
                vm.rescheduleNotifications()
                infoMessage = result.summary
            },
            onError = {
                errorTitle = "Importazione non riuscita"
                errorMessage = it
            }
        )
    }

    val query = search.trimmed.lowercase()
    val filtered = data.members.filter { member ->
        val activeMembership = data.activeMembershipOf(member.id)
        val matchesFilter = when (filter) {
            MemberFilter.all -> true
            MemberFilter.active -> member.isActive
            MemberFilter.expiring -> activeMembership?.let { it.status(data.planOf(it)) } == MembershipStatus.expiring
            MemberFilter.withoutMembership -> activeMembership == null
        }
        if (!matchesFilter) return@filter false
        if (query.isEmpty()) return@filter true
        member.fullName.lowercase().contains(query) ||
            member.phone.lowercase().contains(query) ||
            member.cardCode.lowercase().contains(query) ||
            member.email.lowercase().contains(query)
    }

    ScreenScaffold(
        title = "Iscritti",
        actions = {
            IconButton(onClick = { exportMembers() }) {
                Icon(Icons.Default.Share, contentDescription = "Esporta iscritti Excel")
            }
            IconButton(onClick = {
                importLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-excel"
                    )
                )
            }) {
                Icon(Icons.Default.FileUpload, contentDescription = "Importa iscritti Excel")
            }
            IconButton(onClick = onNewMember) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo iscritto")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SearchField(
                value = search,
                onChange = { search = it },
                placeholder = "Cerca iscritto",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            ChipRow {
                MemberFilter.entries.forEach { item ->
                    ChipFilter(title = item.title, selected = filter == item, onClick = { filter = item })
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Default.Person,
                        title = "Nessun iscritto",
                        message = if (search.isEmpty()) "Aggiungi il primo iscritto con il pulsante +."
                        else "Nessun risultato per la ricerca."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { member ->
                        MemberListRow(member = member, data = data, onClick = { onOpenMember(member.id) })
                    }
                }
            }
        }
    }

    pendingImportBytes?.let {
        ConfirmDialog(
            title = "Importare gli iscritti?",
            message = "Il file Excel verrà letto dal foglio \"Iscritti\". Gli iscritti già presenti (stesso codice tessera, codice fiscale o email) saranno aggiornati; gli altri saranno aggiunti. Gli abbonamenti attivi indicati verranno creati o aggiornati. Se una riga non è valida, l'importazione non modifica nulla.",
            confirmText = "Importa",
            onConfirm = { confirmImport() },
            onDismiss = { pendingImportBytes = null }
        )
    }
    errorMessage?.let { message ->
        MessageDialog(
            title = errorTitle,
            message = message,
            onDismiss = { errorMessage = null }
        )
    }
    infoMessage?.let { message ->
        MessageDialog(
            title = "Importazione completata",
            message = message,
            onDismiss = { infoMessage = null }
        )
    }
}

@Composable
private fun MemberListRow(member: MemberEntity, data: AppData, onClick: (() -> Unit)? = null) {
    val activeMembership = data.activeMembershipOf(member.id)
    val plan = activeMembership?.let { data.planOf(it) }
    val email = member.email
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
        Avatar(
            initials = member.initials,
            color = AppTheme.color(plan?.colorHex ?: "#0E7C6B"),
            size = 44.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = member.fullName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (member.isActive) MaterialTheme.colorScheme.onSurface else AppTheme.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val contactLine = when {
                member.phone.isNotEmpty() -> member.phone
                email.isNotEmpty() -> email
                else -> member.cardCode
            }
            Text(contactLine, fontSize = 12.sp, color = AppTheme.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (activeMembership != null) {
                Text(
                    text = "${activeMembership.planName(plan)} · ${activeMembership.expiryDescription()}",
                    fontSize = 11.sp,
                    color = activeMembership.status(plan).tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text("Nessun abbonamento attivo", fontSize = 11.sp, color = AppTheme.secondaryText)
            }
        }
        Spacer(Modifier.width(6.dp))
        if (activeMembership != null) {
            val status = activeMembership.status(plan)
            StatusBadge(text = status.title, color = status.tint)
        } else {
            StatusBadge(text = if (member.isActive) "Senza piano" else "Sospeso", color = Color(0xFF9CA3AF))
        }
    }
}

@Composable
fun MemberFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    member: MemberEntity?,
    onDismiss: () -> Unit
) {
    var firstName by remember { mutableStateOf(member?.firstName ?: "") }
    var lastName by remember { mutableStateOf(member?.lastName ?: "") }
    var phone by remember { mutableStateOf(member?.phone ?: "") }
    var email by remember { mutableStateOf(member?.email ?: "") }
    var hasBirthDate by remember { mutableStateOf(member?.birthDate != null) }
    var birthDate by remember { mutableLongStateOf(member?.birthDate ?: (now() - 25L * 365L * DAY_MILLIS)) }
    var taxCode by remember { mutableStateOf(member?.taxCode ?: "") }
    var cardCode by remember { mutableStateOf(member?.cardCode ?: "") }
    var isActive by remember { mutableStateOf(member?.isActive ?: true) }
    var allowedLocationIds by remember { mutableStateOf(member?.allowedLocationIDs ?: emptyList()) }
    var gdprConsent by remember { mutableStateOf(member?.gdprConsent ?: false) }
    var marketingConsent by remember { mutableStateOf(member?.marketingConsent ?: false) }
    var notes by remember { mutableStateOf(member?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun generateCardCode(): String {
        val existing = data.members.map { it.cardCode.uppercase() }.toSet()
        var code: String
        do {
            code = "T-${(100000..999999).random()}"
        } while (existing.contains(code))
        return code
    }

    fun save() {
        val first = firstName.trimmed
        val last = lastName.trimmed
        if (first.isEmpty()) {
            errorMessage = "Inserisci il nome."
            return
        }
        if (last.isEmpty()) {
            errorMessage = "Inserisci il cognome."
            return
        }
        var code = cardCode.trimmed.uppercase()
        if (code.isEmpty()) code = generateCardCode()
        val updated = member?.copy(
            firstName = first,
            lastName = last,
            phone = phone.trimmed,
            email = email.trimmed,
            birthDate = if (hasBirthDate) birthDate else null,
            taxCode = taxCode.trimmed.uppercase(),
            cardCode = code,
            isActive = isActive,
            allowedLocationIDs = allowedLocationIds,
            gdprConsent = gdprConsent,
            marketingConsent = marketingConsent,
            notes = notes
        ) ?: MemberEntity(
            firstName = first,
            lastName = last,
            phone = phone.trimmed,
            email = email.trimmed,
            birthDate = if (hasBirthDate) birthDate else null,
            taxCode = taxCode.trimmed.uppercase(),
            cardCode = code,
            isActive = isActive,
            allowedLocationIDs = allowedLocationIds,
            gdprConsent = gdprConsent,
            marketingConsent = marketingConsent,
            notes = notes
        )
        vm.launch {
            vm.dao.upsertMember(updated)
            AuditService.log(
                vm.dao,
                action = if (member == null) "Nuovo iscritto" else "Modifica iscritto",
                details = "$first $last",
                actor = settings.operatorName
            )
            vm.toast.show(if (member == null) "Iscritto creato" else "Iscritto aggiornato")
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (member == null) "Nuovo iscritto" else "Modifica iscritto",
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
                ToggleRow(title = "Data di nascita", checked = hasBirthDate, onCheckedChange = { hasBirthDate = it })
                if (hasBirthDate) {
                    DatePickerField(label = "Nascita", millis = birthDate, onChange = { birthDate = it })
                }
                OutlinedTextField(value = taxCode, onValueChange = { taxCode = it }, label = { Text("Codice fiscale") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Spacer(Modifier.height(4.dp))
                FieldLabel("Tessera")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cardCode,
                        onValueChange = { cardCode = it.uppercase() },
                        label = { Text("Codice tessera") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { cardCode = generateCardCode() }) { Text("Genera", fontWeight = FontWeight.SemiBold) }
                }
                ToggleRow(title = "Iscritto attivo", checked = isActive, onCheckedChange = { isActive = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Sedi abilitate")
                val activeLocations = data.locations.filter { it.isActive }
                if (activeLocations.isEmpty()) {
                    Text("Nessuna sede configurata.", fontSize = 13.sp, color = AppTheme.secondaryText)
                } else {
                    activeLocations.forEach { location ->
                        ToggleRow(
                            title = location.name,
                            checked = allowedLocationIds.contains(location.id),
                            onCheckedChange = { checked ->
                                allowedLocationIds = if (checked) allowedLocationIds + location.id
                                else allowedLocationIds - location.id
                            }
                        )
                    }
                }
                Text("Se non selezioni alcuna sede, l'iscritto può accedere a tutte.", fontSize = 12.sp, color = AppTheme.secondaryText)

                Spacer(Modifier.height(4.dp))
                FieldLabel("Consensi")
                ToggleRow(title = "Consenso privacy (GDPR)", checked = gdprConsent, onCheckedChange = { gdprConsent = it })
                ToggleRow(title = "Consenso comunicazioni commerciali", checked = marketingConsent, onCheckedChange = { marketingConsent = it })

                Spacer(Modifier.height(4.dp))
                FieldLabel("Note")
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it }, label = { Text("Note interne") },
                    minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { msg ->
        ConfirmDialog(
            title = "Controlla i dati",
            message = msg,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

@Composable
fun MemberDetailScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    memberId: String,
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit
) {
    val context = LocalContext.current
    val member = data.member(memberId)
    if (member == null) {
        ScreenScaffold(title = "Iscritto", onBack = onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Iscritto non trovato.", color = AppTheme.secondaryText)
            }
        }
        return
    }

    var dialog by remember { mutableStateOf<MemberDialog?>(null) }
    var cancelMembershipId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var menuForMembershipId by remember { mutableStateOf<String?>(null) }

    val activeMembership = data.activeMembershipOf(member.id)
    val activePlan = activeMembership?.let { data.planOf(it) }
    val memberships = data.membershipsOf(member.id)
    val checkIns = data.checkInsOf(member.id).take(6)
    val payments = data.paymentsOf(member.id).take(6)
    val bookings = data.bookingsOf(member.id)
        .filter { booking -> booking.status.isActive && data.session(booking.sessionId) != null }
        .sortedBy { data.session(it.sessionId)?.startDate ?: Long.MAX_VALUE }
        .take(6)

    fun performCheckIn() {
        val selectedId = settings.selectedLocationId
        val selectedLocation = data.locations.firstOrNull { it.id == selectedId && it.isActive }
        val location = if (selectedLocation != null && data.bestMembershipFor(member.id, selectedLocation.id) != null) {
            selectedLocation
        } else {
            activeMembership?.let { membership ->
                data.locations.firstOrNull { it.isActive && membership.isValidFor(activePlan, it.id) }
            } ?: data.locations.firstOrNull { it.isActive } ?: data.locations.firstOrNull()
        }
        if (location == null) {
            errorMessage = "Nessuna sede attiva configurata."
            return
        }
        vm.launch(
            block = {
                CheckInService.checkIn(
                    dao = vm.dao,
                    member = member,
                    location = location,
                    membership = data.bestMembershipFor(member.id, location.id),
                    blockDuplicates = settings.blockDuplicateCheckIn,
                    operatorName = settings.operatorName
                )
                vm.toast.show("Ingresso registrato in ${location.name}")
            },
            onError = { errorMessage = it }
        )
    }

    ScreenScaffold(
        title = member.fullName,
        onBack = onBack,
        actions = {
            IconButton(onClick = { dialog = MemberDialog.Qr }) {
                Icon(Icons.Default.QrCode, contentDescription = "Tessera QR")
            }
            IconButton(onClick = { dialog = MemberDialog.Edit }) {
                Icon(Icons.Default.Edit, contentDescription = "Modifica")
            }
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
            // Header
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            initials = member.initials,
                            color = AppTheme.color(activePlan?.colorHex ?: "#0E7C6B"),
                            size = 60.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(member.fullName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(member.cardCode, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = AppTheme.secondaryText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(
                                    text = if (member.isActive) "Attivo" else "Sospeso",
                                    color = if (member.isActive) AppTheme.success else Color(0xFF9CA3AF)
                                )
                                if (activeMembership != null) {
                                    val status = activeMembership.status(activePlan)
                                    StatusBadge(text = status.title, color = status.tint)
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.separator))
                    if (activeMembership != null) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(activeMembership.planName(activePlan), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(activeMembership.creditsDescription(activePlan), fontSize = 12.sp, color = AppTheme.secondaryText)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    activeMembership.expiryDescription(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activeMembership.status(activePlan).tint
                                )
                                Text("Dal ${activeMembership.startDate.shortDate()}", fontSize = 11.sp, color = AppTheme.secondaryText)
                            }
                        }
                    } else {
                        Text(
                            "Nessun abbonamento attivo. Registra un nuovo abbonamento o un ingresso singolo.",
                            fontSize = 13.sp,
                            color = AppTheme.secondaryText
                        )
                    }
                }
            }

            // Azioni
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeMembership != null) {
                    PrimaryButton(text = "Registra ingresso", icon = Icons.Default.VerifiedUser, onClick = { performCheckIn() })
                } else {
                    PrimaryButton(text = "Vendi abbonamento", icon = Icons.Default.CreditCard, onClick = { dialog = MemberDialog.SellMembership })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(
                        text = if (activeMembership == null) "Altro piano" else "Rinnova",
                        icon = Icons.Default.CreditCard,
                        onClick = { dialog = MemberDialog.SellMembership },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Ingresso singolo",
                        icon = Icons.Default.ConfirmationNumber,
                        onClick = { dialog = MemberDialog.SellEntry },
                        modifier = Modifier.weight(1f)
                    )
                }
                SecondaryButton(
                    text = "Mostra tessera QR",
                    icon = Icons.Default.QrCode,
                    onClick = { dialog = MemberDialog.Qr }
                )
            }

            // Informazioni
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Informazioni", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (member.phone.isNotEmpty()) InfoRow(Icons.Default.Phone, "Telefono", member.phone)
                    if (member.email.isNotEmpty()) InfoRow(Icons.Default.Email, "Email", member.email)
                    member.birthDate?.let { InfoRow(Icons.Default.Cake, "Nascita", it.shortDate()) }
                    if (member.taxCode.isNotEmpty()) InfoRow(Icons.Default.Description, "Codice fiscale", member.taxCode)
                    val allowedText = if (member.allowedLocationIDs.isEmpty()) "Tutte le sedi"
                    else data.locations.filter { member.allowedLocationIDs.contains(it.id) }.map { it.name }.joinToString(", ")
                        .ifEmpty { "Tutte le sedi" }
                    InfoRow(Icons.Default.LocationOn, "Sedi abilitate", allowedText)
                    InfoRow(Icons.Default.VerifiedUser, "Consenso GDPR", if (member.gdprConsent) "Sì" else "No")
                    InfoRow(Icons.Default.Campaign, "Marketing", if (member.marketingConsent) "Sì" else "No")
                    if (member.notes.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.separator))
                        Text("Note", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.secondaryText)
                        Text(member.notes, fontSize = 14.sp)
                    }
                }
            }

            // Abbonamenti
            SectionTitle("Abbonamenti")
            if (memberships.isEmpty()) {
                AppCard(padding = 14.dp) {
                    Text("Nessun abbonamento registrato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                }
            } else {
                memberships.forEach { membership ->
                    val plan = data.planOf(membership)
                    val status = membership.status(plan)
                    val showMenu = membership.isSuspended ||
                        (status != MembershipStatus.cancelled && status != MembershipStatus.expired && status != MembershipStatus.exhausted)
                    AppCard(padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(membership.planName(plan), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("Dal ${membership.startDate.shortDate()} · ${membership.pricePaid.euro()}", fontSize = 12.sp, color = AppTheme.secondaryText)
                                }
                                StatusBadge(text = status.title, color = status.tint)
                                if (showMenu) {
                                    Box {
                                        IconButton(onClick = { menuForMembershipId = membership.id }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "Azioni", tint = AppTheme.secondaryText)
                                        }
                                        DropdownMenu(
                                            expanded = menuForMembershipId == membership.id,
                                            onDismissRequest = { menuForMembershipId = null }
                                        ) {
                                            if (membership.isSuspended) {
                                                DropdownMenuItem(
                                                    text = { Text("Riattiva") },
                                                    leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                                                    onClick = {
                                                        menuForMembershipId = null
                                                        vm.launch {
                                                            SubscriptionService.unfreeze(vm.dao, membership)
                                                            vm.toast.show("Abbonamento riattivato")
                                                        }
                                                    }
                                                )
                                            } else if (membership.canFreeze(plan)) {
                                                DropdownMenuItem(
                                                    text = { Text("Sospendi") },
                                                    leadingIcon = { Icon(Icons.Default.Pause, null) },
                                                    onClick = {
                                                        menuForMembershipId = null
                                                        vm.launch {
                                                            SubscriptionService.freeze(vm.dao, membership)
                                                            vm.toast.show("Abbonamento sospeso")
                                                        }
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Annulla abbonamento", color = AppTheme.danger) },
                                                leadingIcon = { Icon(Icons.Default.Cancel, null, tint = AppTheme.danger) },
                                                onClick = {
                                                    menuForMembershipId = null
                                                    cancelMembershipId = membership.id
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    membership.creditsDescription(plan),
                                    fontSize = 12.sp,
                                    color = AppTheme.secondaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(membership.expiryDescription(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = status.tint)
                            }
                        }
                    }
                }
            }

            // Ultimi ingressi
            SectionTitle("Ultimi ingressi")
            AppCard(padding = 14.dp) {
                if (checkIns.isEmpty()) {
                    Text("Nessun ingresso registrato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        checkIns.forEach { checkIn ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = checkIn.kind.tint, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        checkIn.kind.title + if (checkIn.amountPaid > 0) " · ${checkIn.amountPaid.euro()}" else "",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${checkIn.date.shortDate()} ${checkIn.date.shortTime()} · ${data.locationName(checkIn.locationId)}",
                                        fontSize = 12.sp,
                                        color = AppTheme.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pagamenti
            SectionTitle("Pagamenti")
            AppCard(padding = 14.dp) {
                if (payments.isEmpty()) {
                    Text("Nessun pagamento registrato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        payments.forEach { payment ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CreditCard, contentDescription = null, tint = payment.method.tint, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(payment.receiptNumber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${payment.kindDescription} · ${payment.date.shortDate()} · ${payment.method.title}",
                                        fontSize = 11.sp,
                                        color = AppTheme.secondaryText
                                    )
                                }
                                Text(payment.amount.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    vm.launch {
                                        val pdf = PdfService.receiptPDF(
                                            payment = payment,
                                            businessName = settings.displayBusinessName,
                                            location = data.location(payment.locationId),
                                            member = member
                                        )
                                        val name = ReceiptService.safeFileName("ricevuta-${payment.receiptNumber}", "pdf")
                                        val uri = ShareManager.writeSharedFile(context, name, pdf)
                                        ShareManager.shareFile(context, uri, "application/pdf", "Condividi ricevuta")
                                    }
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Condividi ricevuta", tint = AppTheme.brand)
                                }
                            }
                        }
                    }
                }
            }

            // Prenotazioni
            SectionTitle("Prenotazioni corsi")
            AppCard(padding = 14.dp) {
                if (bookings.isEmpty()) {
                    Text("Nessuna prenotazione attiva.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        bookings.forEach { booking ->
                            val session = data.session(booking.sessionId) ?: return@forEach
                            val course = data.course(session.courseId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSession(session.id) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(session.title(course), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${session.startDate.shortDate()} · ${session.timeRange()} · ${data.room(session.roomId)?.name ?: "Sala"}",
                                        fontSize = 12.sp,
                                        color = AppTheme.secondaryText
                                    )
                                }
                                StatusBadge(text = booking.status.title, color = booking.status.tint)
                            }
                        }
                    }
                }
            }

            DangerButton(text = "Elimina iscritto", icon = Icons.Default.Delete, onClick = { dialog = MemberDialog.Delete })
            Spacer(Modifier.height(16.dp))
        }
    }

    when (dialog) {
        MemberDialog.Edit -> MemberFormDialog(vm, data, settings, member, onDismiss = { dialog = null })
        MemberDialog.Qr -> MemberQrDialog(vm, data, settings, member, onDismiss = { dialog = null })
        MemberDialog.SellMembership -> {
            SellMembershipDialog(
                vm = vm,
                data = data,
                settings = settings,
                preselectedMember = member,
                preselectedPlanId = activeMembership?.planId,
                onDismiss = { dialog = null }
            )
        }
        MemberDialog.SellEntry -> {
            SellSingleEntryDialog(
                vm = vm,
                data = data,
                settings = settings,
                preselectedMemberId = member.id,
                onDismiss = { dialog = null }
            )
        }
        MemberDialog.Delete -> {
            ConfirmDialog(
                title = "Eliminare l'iscritto?",
                message = "Verranno eliminati anche abbonamenti, ingressi, pagamenti e prenotazioni di ${member.fullName}.",
                confirmText = "Elimina definitivamente",
                destructive = true,
                onConfirm = {
                    vm.launch {
                        data.membershipsOf(member.id).forEach { vm.dao.deleteMembership(it) }
                        data.checkInsOf(member.id).forEach { vm.dao.deleteCheckIn(it) }
                        data.paymentsOf(member.id).forEach { vm.dao.deletePayment(it) }
                        data.bookingsOf(member.id).forEach { vm.dao.deleteBooking(it) }
                        vm.dao.deleteMember(member)
                        vm.toast.show("Iscritto eliminato")
                    }
                    dialog = null
                    onBack()
                },
                onDismiss = { dialog = null }
            )
        }
        null -> Unit
    }

    cancelMembershipId?.let { id ->
        val membership = memberships.firstOrNull { it.id == id }
        ConfirmDialog(
            title = "Annullare l'abbonamento?",
            message = "L'abbonamento verrà disattivato ma resterà nello storico dell'iscritto.",
            confirmText = "Annulla abbonamento",
            destructive = true,
            onConfirm = {
                if (membership != null) {
                    vm.launch {
                        SubscriptionService.cancel(vm.dao, membership)
                        vm.toast.show("Abbonamento annullato")
                    }
                }
                cancelMembershipId = null
            },
            onDismiss = { cancelMembershipId = null }
        )
    }

    errorMessage?.let { msg ->
        ConfirmDialog(
            title = "Operazione non riuscita",
            message = msg,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

private sealed interface MemberDialog {
    data object Edit : MemberDialog
    data object Qr : MemberDialog
    data object SellMembership : MemberDialog
    data object SellEntry : MemberDialog
    data object Delete : MemberDialog
}

@Composable
fun MemberQrDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    member: MemberEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cardCode = member.cardCode.ifBlank { "T-${member.id.take(6).uppercase()}" }
    val bitmap = remember(cardCode) { QrService.qrBitmap(cardCode, 640) }
    val location = data.location(settings.selectedLocationId)

    fun badge() = QrService.badgeBitmap(
        businessName = settings.displayBusinessName,
        locationName = location?.name,
        memberName = member.fullName,
        cardCode = cardCode
    )

    fun caption(): String {
        val locationSuffix = location?.name?.let { " – $it" } ?: ""
        return "Ciao ${member.firstName}, ecco la tua tessera ${settings.displayBusinessName}$locationSuffix. " +
            "Codice tessera: $cardCode. Mostra il QR in reception per registrare l'ingresso."
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(title = "Tessera iscritto", onBack = onDismiss) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .border(1.dp, AppTheme.separator, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "QR tessera ${member.cardCode}",
                        modifier = Modifier.size(230.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(member.fullName, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(cardCode, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = AppTheme.brand)
                    Text(
                        "Mostra il QR in reception per registrare l'ingresso.",
                        fontSize = 13.sp,
                        color = AppTheme.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }

                AppCard(padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Invia la tessera allo studente", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "L'immagine include il nome dell'attività, il nome dell'iscritto, il QR e il codice tessera. " +
                                "Puoi inviarla su WhatsApp con una didascalia già pronta.",
                            fontSize = 12.sp,
                            color = AppTheme.secondaryText
                        )
                        PrimaryButton(
                            text = "Invia via WhatsApp",
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = {
                                vm.launch {
                                    val image = badge()
                                    val uri = QrService.saveBadge(context, image, cardCode)
                                    val text = caption()
                                    val opened = ShareManager.shareImageToWhatsApp(context, uri, text)
                                    if (!opened) {
                                        ShareManager.shareFile(context, uri, "image/png", "Invia tessera", text)
                                        vm.toast.show("WhatsApp non trovato: scegli un'app per inviare la tessera", com.presenzepro.app.domain.ToastStyle.info)
                                    }
                                }
                            }
                        )
                        SecondaryButton(
                            text = "Salva immagine",
                            icon = Icons.Default.SaveAlt,
                            onClick = {
                                val image = badge()
                                val saved = ShareManager.saveImageToGallery(context, image, "tessera-${cardCode}")
                                vm.toast.show(
                                    if (saved) "Immagine salvata in Galleria (Pictures/Presenze Pro)"
                                    else "Impossibile salvare l'immagine",
                                    if (saved) com.presenzepro.app.domain.ToastStyle.success else com.presenzepro.app.domain.ToastStyle.error
                                )
                            }
                        )
                        SecondaryButton(
                            text = "Condividi immagine",
                            icon = Icons.Default.Share,
                            onClick = {
                                vm.launch {
                                    val image = badge()
                                    val uri = QrService.saveBadge(context, image, cardCode)
                                    ShareManager.shareFile(context, uri, "image/png", "Condividi tessera", caption())
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun MemberPickerDialog(
    data: AppData,
    title: String = "Seleziona iscritto",
    onSelect: (MemberEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val query = search.trimmed.lowercase()
    val active = data.members.filter { it.isActive }
    val filtered = if (query.isEmpty()) active else active.filter { member ->
        member.fullName.lowercase().contains(query) ||
            member.phone.lowercase().contains(query) ||
            member.cardCode.lowercase().contains(query)
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(title = title, onBack = onDismiss) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                SearchField(
                    value = search,
                    onChange = { search = it },
                    placeholder = "Cerca iscritto",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                if (filtered.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.Person,
                        title = "Nessun iscritto",
                        message = "Nessun risultato per la ricerca."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { member ->
                            val activeMembership = data.activeMembershipOf(member.id)
                            val plan = activeMembership?.let { data.planOf(it) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AppTheme.card)
                                    .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelect(member)
                                        onDismiss()
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Avatar(member.initials, AppTheme.color(plan?.colorHex ?: "#0E7C6B"), 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(member.fullName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (member.phone.isEmpty()) member.cardCode else member.phone,
                                        fontSize = 12.sp,
                                        color = AppTheme.secondaryText
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.secondaryText)
                            }
                        }
                    }
                }
            }
        }
    }
}

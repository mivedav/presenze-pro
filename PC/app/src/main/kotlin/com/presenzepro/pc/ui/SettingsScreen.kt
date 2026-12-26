package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import java.util.Locale

private enum class SettingsTab(val label: String) {
    BUSINESS("Attività"),
    LOCATIONS("Sedi"),
    ROOMS("Sale"),
    PLANS("Piani"),
    STAFF("Staff"),
    SYNC("Sincronizza e backup")
}

@Composable
fun SettingsScreen(controller: AppController) {
    var tab by remember { mutableStateOf(SettingsTab.BUSINESS) }
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle("Impostazioni", "Configurazione dell'attività, struttura, piani e sincronizzazione") {
            SettingsTab.entries.forEach { t -> FilterChip(t.label, tab == t) { tab = t } }
        }
        when (tab) {
            SettingsTab.BUSINESS -> BusinessSettingsTab(controller)
            SettingsTab.LOCATIONS -> LocationsTab(controller)
            SettingsTab.ROOMS -> RoomsTab(controller)
            SettingsTab.PLANS -> PlansTab(controller)
            SettingsTab.STAFF -> StaffTab(controller)
            SettingsTab.SYNC -> ConfigSyncTab(controller)
        }
    }
}

@Composable
private fun BusinessSettingsTab(controller: AppController) {
    val data = controller.data
    var businessName by remember(data.settings) { mutableStateOf(data.settings.businessName) }
    var operatorName by remember(data.settings) { mutableStateOf(data.settings.operatorName) }
    var leadDaysText by remember(data.settings) { mutableStateOf(data.settings.leadDays.toString()) }
    var lowCreditText by remember(data.settings) { mutableStateOf(data.settings.lowCreditThreshold.toString()) }
    var blockDuplicate by remember(data.settings) { mutableStateOf(data.settings.blockDuplicateCheckIn) }
    var selectedLocationId by remember(data.settings) { mutableStateOf(data.settings.selectedLocationId) }

    val leadDays = leadDaysText.toIntOrNull()
    val lowCredit = lowCreditText.toIntOrNull()
    val valid = operatorName.isNotBlank() && leadDays != null && leadDays in 1..30 && lowCredit != null && lowCredit in 0..10

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), padding = 18) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Dati attività e preferenze")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormField("Nome attività", businessName, { businessName = it }, Modifier.weight(1f))
                    FormField("Nome operatore", operatorName, { operatorName = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormField("Giorni preavviso scadenze (1-30)", leadDaysText, { leadDaysText = it.replace(Regex("[^0-9]"), "").take(2) }, Modifier.weight(1f))
                    FormField("Soglia crediti bassi (0-10)", lowCreditText, { lowCreditText = it.replace(Regex("[^0-9]"), "").take(2) }, Modifier.weight(1f))
                    IdDropdown(
                        "Sede selezionata",
                        selectedLocationId,
                        listOf<Pair<String?, String>>(null to "Tutte le sedi") + data.locations.map { it.id to it.name },
                        { selectedLocationId = it },
                        Modifier.weight(1.2f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(blockDuplicate, { blockDuplicate = it })
                    Column {
                        Text("Blocca doppio ingresso nello stesso giorno", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Impedisce due check-in per lo stesso iscritto nella stessa sede nella stessa giornata.", fontSize = 11.sp, color = Palette.TextSecondary)
                    }
                }
                if (!valid) {
                    Text("Controlla i valori: operatore obbligatorio, preavviso 1-30, soglia crediti 0-10.", fontSize = 12.sp, color = Palette.Danger)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Salva impostazioni", {
                        val ok = controller.mutate("Impostazioni salvate.") { d ->
                            d.copy(
                                settings = d.settings.copy(
                                    businessName = businessName.trim(), operatorName = operatorName.trim(),
                                    leadDays = leadDays ?: d.settings.leadDays,
                                    lowCreditThreshold = lowCredit ?: d.settings.lowCreditThreshold,
                                    blockDuplicateCheckIn = blockDuplicate,
                                    selectedLocationId = selectedLocationId?.takeIf { id -> d.locations.any { it.id == id } }
                                )
                            )
                        }
                        if (ok) controller.showInfo("Impostazioni salvate.")
                    }, enabled = valid)
                    SecondaryButton("Ripristina", {
                        businessName = data.settings.businessName
                        operatorName = data.settings.operatorName
                        leadDaysText = data.settings.leadDays.toString()
                        lowCreditText = data.settings.lowCreditThreshold.toString()
                        blockDuplicate = data.settings.blockDuplicateCheckIn
                        selectedLocationId = data.settings.selectedLocationId
                    })
                }
            }
        }
        PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), padding = 16) {
            Column {
                SectionTitle("Riepilogo archivio")
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LabelValue("Sedi", data.locations.size.toString())
                    LabelValue("Sale", data.rooms.size.toString())
                    LabelValue("Istruttori", data.instructors.size.toString())
                    LabelValue("Piani", data.plans.size.toString())
                    LabelValue("Iscritti", data.members.size.toString())
                    LabelValue("Abbonamenti", data.memberships.size.toString())
                    LabelValue("Corsi", data.courses.size.toString())
                    LabelValue("Lezioni", data.sessions.size.toString())
                    LabelValue("Prenotazioni", data.bookings.size.toString())
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LocationsTab(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Location?>(null) }
    var deleteTarget by remember { mutableStateOf<Location?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sedi (${data.locations.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            PrimaryButton("+ Nuova sede", { showNew = true })
        }
        if (data.locations.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessuna sede configurata. Aggiungi la prima sede per iniziare.")
            }
        }
        data.locations.forEach { location ->
            val selected = location.id == data.settings.selectedLocationId
            PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 14) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).background(parseColor(location.colorHex, Palette.Primary), androidx.compose.foundation.shape.RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(location.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            if (selected) Badge("Sede corrente", Palette.Primary, Palette.PrimarySoft)
                            if (!location.isActive) Badge("Disattiva", Palette.Danger, Palette.DangerSoft)
                        }
                        Text(
                            listOf(
                                location.fullAddress.takeIf { it.isNotBlank() } ?: "Indirizzo non indicato",
                                location.phone.takeIf { it.isNotBlank() },
                                location.email.takeIf { it.isNotBlank() }
                            ).filterNotNull().joinToString(" • "),
                            fontSize = 12.sp, color = Palette.TextSecondary
                        )
                        Text(
                            "Orari: ${location.openingHours.ifBlank { "—" }} • Ingresso singolo ${location.singleEntryPrice.euro()} • ${data.rooms.count { it.locationId == location.id }} sale",
                            fontSize = 11.sp, color = Palette.TextSecondary
                        )
                    }
                    SecondaryButton("Modifica", { editing = location })
                    Spacer(Modifier.width(6.dp))
                    SecondaryButton(if (location.isActive) "Disattiva" else "Riattiva", {
                        controller.mutate(if (location.isActive) "Sede disattivata." else "Sede riattivata.") { d ->
                            d.copy(locations = d.locations.map { if (it.id == location.id) it.copy(isActive = !it.isActive) else it })
                        }
                    })
                    Spacer(Modifier.width(6.dp))
                    DangerButton("Elimina", { deleteTarget = location })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        LocationDialog(initial = null, onDismiss = { showNew = false }) { location ->
            showNew = false
            controller.mutate("Sede aggiunta.") { d ->
                d.copy(
                    locations = d.locations + location,
                    settings = if (d.settings.selectedLocationId == null) d.settings.copy(selectedLocationId = location.id) else d.settings
                )
            }
        }
    }
    editing?.let { location ->
        LocationDialog(initial = location, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Sede aggiornata.") { d ->
                d.copy(locations = d.locations.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    deleteTarget?.let { location ->
        val roomIds = data.rooms.filter { it.locationId == location.id }.map { it.id }.toSet()
        ConfirmDialog(
            title = "Eliminare la sede?",
            message = "Verrà eliminata ${location.name} con ${roomIds.size} sale collegate. Iscritti, abbonamenti, corsi e movimenti restano archiviati: i riferimenti alla sede vengono rimossi. L'operazione non può essere annullata.",
            confirmText = "Elimina sede e sale",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Sede eliminata.") { d ->
                    d.copy(
                        settings = if (d.settings.selectedLocationId == location.id) d.settings.copy(selectedLocationId = null) else d.settings,
                        rooms = d.rooms.filter { it.locationId != location.id },
                        locations = d.locations.filter { it.id != location.id },
                        members = d.members.map { m -> if (location.id in m.allowedLocationIDs) m.copy(allowedLocationIDs = m.allowedLocationIDs - location.id) else m },
                        plans = d.plans.map { p -> if (location.id in p.allowedLocationIDs) p.copy(allowedLocationIDs = p.allowedLocationIDs - location.id) else p },
                        instructors = d.instructors.map { i -> if (location.id in i.locationIDs) i.copy(locationIDs = i.locationIDs - location.id) else i },
                        staff = d.staff.map { s -> if (s.locationId == location.id) s.copy(locationId = null) else s },
                        memberships = d.memberships.map { m -> if (m.purchasedAtLocationId == location.id) m.copy(purchasedAtLocationId = null) else m },
                        checkIns = d.checkIns.map { c -> if (c.locationId == location.id) c.copy(locationId = null) else c },
                        payments = d.payments.map { p -> if (p.locationId == location.id) p.copy(locationId = null) else p },
                        courses = d.courses.map { c ->
                            if (c.locationId == location.id) c.copy(locationId = null, roomId = null)
                            else if (c.roomId in roomIds) c.copy(roomId = null) else c
                        },
                        sessions = d.sessions.map { s -> if (s.roomId in roomIds) s.copy(roomId = null) else s }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun LocationDialog(initial: Location?, onDismiss: () -> Unit, onSave: (Location) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    var postalCode by remember { mutableStateOf(initial?.postalCode ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: "#0E7C6B") }
    var openingHours by remember { mutableStateOf(initial?.openingHours ?: "Lun-Ven 07:00-22:00") }
    var singleEntryText by remember { mutableStateOf(String.format(Locale.ITALY, "%.2f", initial?.singleEntryPrice ?: 10.0)) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    FormDialog(
        title = if (initial == null) "Nuova sede" else "Modifica sede",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            val base = initial ?: Location(name = name.trim())
            onSave(
                base.copy(
                    name = name.trim(), address = address.trim(), city = city.trim(), postalCode = postalCode.trim(),
                    phone = phone.trim(), email = email.trim(), colorHex = colorHex.trim().ifBlank { "#0E7C6B" },
                    openingHours = openingHours.trim(), singleEntryPrice = singleEntryText.toDoubleOrZero().coerceAtLeast(0.0),
                    isActive = isActive
                )
            )
        }
    ) {
        FormField("Nome sede *", name, { name = it })
        FormField("Indirizzo", address, { address = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Città", city, { city = it }, Modifier.weight(1f))
            FormField("CAP", postalCode, { postalCode = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Telefono", phone, { phone = it }, Modifier.weight(1f))
            FormField("Email", email, { email = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Colore (hex)", colorHex, { colorHex = it }, Modifier.weight(1f))
            FormField("Prezzo ingresso singolo (€)", singleEntryText, { singleEntryText = it }, Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 18.dp)) {
                Checkbox(isActive, { isActive = it })
                Text("Sede attiva", fontSize = 12.sp)
            }
        }
        FormField("Orari di apertura", openingHours, { openingHours = it })
    }
}

@Composable
private fun RoomsTab(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Room?>(null) }
    var deleteTarget by remember { mutableStateOf<Room?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sale (${data.rooms.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            PrimaryButton("+ Nuova sala", { showNew = true })
        }
        if (data.rooms.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessuna sala configurata. Aggiungi le sale per assegnarle ai corsi.")
            }
        }
        data.rooms.forEach { room ->
            val location = data.location(room.locationId)
            val courses = data.courses.count { it.roomId == room.id }
            PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 12) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${location?.name ?: "Senza sede"} • Capienza ${room.capacity} • ${courses} corsi",
                            fontSize = 12.sp, color = Palette.TextSecondary
                        )
                    }
                    SecondaryButton("Modifica", { editing = room })
                    Spacer(Modifier.width(6.dp))
                    DangerButton("Elimina", { deleteTarget = room })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        RoomDialog(initial = null, data = data, onDismiss = { showNew = false }) { room ->
            showNew = false
            controller.mutate("Sala aggiunta.") { d -> d.copy(rooms = d.rooms + room) }
        }
    }
    editing?.let { room ->
        RoomDialog(initial = room, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Sala aggiornata.") { d ->
                d.copy(rooms = d.rooms.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    deleteTarget?.let { room ->
        ConfirmDialog(
            title = "Eliminare la sala?",
            message = "Verrà eliminata ${room.name}. Corsi e lezioni che la usano resteranno senza sala assegnata.",
            confirmText = "Elimina sala",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Sala eliminata.") { d ->
                    d.copy(
                        rooms = d.rooms.filter { it.id != room.id },
                        courses = d.courses.map { if (it.roomId == room.id) it.copy(roomId = null) else it },
                        sessions = d.sessions.map { if (it.roomId == room.id) it.copy(roomId = null) else it }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun RoomDialog(initial: Room?, data: StoreData, onDismiss: () -> Unit, onSave: (Room) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var capacityText by remember { mutableStateOf((initial?.capacity ?: 12).toString()) }
    var locationId by remember { mutableStateOf(initial?.locationId ?: data.settings.selectedLocationId ?: data.locations.firstOrNull()?.id) }
    FormDialog(
        title = if (initial == null) "Nuova sala" else "Modifica sala",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            val base = initial ?: Room(name = name.trim())
            onSave(base.copy(name = name.trim(), capacity = capacityText.toIntOrZero().coerceAtLeast(1), locationId = locationId))
        },
        width = 480
    ) {
        FormField("Nome sala *", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Capienza", capacityText, { capacityText = it.replace(Regex("[^0-9]"), "").take(3) }, Modifier.weight(1f))
            IdDropdown(
                "Sede",
                locationId,
                listOf<Pair<String?, String>>(null to "Nessuna sede") + data.locations.map { it.id to it.name },
                { locationId = it },
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PlansTab(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MembershipPlan?>(null) }
    var deleteTarget by remember { mutableStateOf<MembershipPlan?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Piani di abbonamento (${data.plans.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            PrimaryButton("+ Nuovo piano", { showNew = true })
        }
        if (data.plans.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessun piano configurato. Crea i piani di abbonamento da vendere agli iscritti.")
            }
        }
        data.plans.forEach { plan ->
            val sold = data.memberships.count { it.planId == plan.id }
            val activeSold = data.memberships.count { it.planId == plan.id && it.isUsable(plan, now()) }
            PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 14) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).background(parseColor(plan.colorHex, Palette.Primary), androidx.compose.foundation.shape.RoundedCornerShape(5.dp)))
                            Spacer(Modifier.width(8.dp))
                            Text(plan.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            Badge(if (plan.type == PlanType.credits) "Ingressi" else "Tempo", Palette.Blue, Palette.BlueSoft)
                            if (!plan.isActive) Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
                        }
                        Text(
                            "${plan.price.euro()} • ${plan.typeDescription} • ${plan.maxFreezes} sospensioni • ${sold} venduti (${activeSold} attivi)",
                            fontSize = 12.sp, color = Palette.TextSecondary
                        )
                        val locs = if (plan.allowedLocationIDs.isEmpty()) "Tutte le sedi"
                        else plan.allowedLocationIDs.mapNotNull { data.location(it)?.name }.joinToString(", ")
                        Text("Sedi: $locs${if (plan.notes.isNotBlank()) " • ${plan.notes}" else ""}", fontSize = 11.sp, color = Palette.TextSecondary)
                    }
                    SecondaryButton("Modifica", { editing = plan })
                    Spacer(Modifier.width(6.dp))
                    SecondaryButton(if (plan.isActive) "Disattiva" else "Riattiva", {
                        controller.mutate(if (plan.isActive) "Piano disattivato." else "Piano riattivato.") { d ->
                            d.copy(plans = d.plans.map { if (it.id == plan.id) it.copy(isActive = !it.isActive) else it })
                        }
                    })
                    Spacer(Modifier.width(6.dp))
                    DangerButton("Elimina", { deleteTarget = plan })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        PlanDialog(initial = null, data = data, onDismiss = { showNew = false }) { plan ->
            showNew = false
            controller.mutate("Piano aggiunto.") { d -> d.copy(plans = d.plans + plan) }
        }
    }
    editing?.let { plan ->
        PlanDialog(initial = plan, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Piano aggiornato.") { d ->
                d.copy(plans = d.plans.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    deleteTarget?.let { plan ->
        val used = data.memberships.count { it.planId == plan.id }
        if (used > 0) {
            ConfirmDialog(
                title = "Piano utilizzato",
                message = "${plan.name} è collegato a $used abbonamenti e non può essere eliminato. Puoi disattivarlo per non venderlo più.",
                confirmText = "Disattiva piano",
                onConfirm = {
                    deleteTarget = null
                    controller.mutate("Piano disattivato.") { d ->
                        d.copy(plans = d.plans.map { if (it.id == plan.id) it.copy(isActive = false) else it })
                    }
                },
                onDismiss = { deleteTarget = null }
            )
        } else {
            ConfirmDialog(
                title = "Eliminare il piano?",
                message = "Verrà eliminato ${plan.name}. L'operazione non può essere annullata.",
                confirmText = "Elimina piano",
                destructive = true,
                onConfirm = {
                    deleteTarget = null
                    controller.mutate("Piano eliminato.") { d -> d.copy(plans = d.plans.filter { it.id != plan.id }) }
                },
                onDismiss = { deleteTarget = null }
            )
        }
    }
}

@Composable
private fun PlanDialog(initial: MembershipPlan?, data: StoreData, onDismiss: () -> Unit, onSave: (MembershipPlan) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: PlanType.credits) }
    var priceText by remember { mutableStateOf(String.format(Locale.ITALY, "%.2f", initial?.price ?: 0.0)) }
    var creditsText by remember { mutableStateOf((initial?.credits ?: 10).toString()) }
    var durationText by remember { mutableStateOf((initial?.durationDays ?: 30).toString()) }
    var validityText by remember { mutableStateOf((initial?.validityDays ?: 0).toString()) }
    var graceText by remember { mutableStateOf((initial?.graceDays ?: 0).toString()) }
    var maxFreezesText by remember { mutableStateOf((initial?.maxFreezes ?: 1).toString()) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: "#0E7C6B") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var locationIds by remember { mutableStateOf(initial?.allowedLocationIDs?.toSet() ?: emptySet()) }

    FormDialog(
        title = if (initial == null) "Nuovo piano" else "Modifica piano",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = name.isNotBlank() && priceText.toDoubleOrZero() >= 0,
        onConfirm = {
            val base = initial ?: MembershipPlan(name = name.trim(), type = type, price = 0.0)
            onSave(
                base.copy(
                    name = name.trim(), type = type, price = priceText.toDoubleOrZero(),
                    credits = creditsText.toIntOrZero().coerceAtLeast(0),
                    durationDays = durationText.toIntOrZero().coerceAtLeast(1),
                    validityDays = validityText.toIntOrZero().coerceAtLeast(0),
                    graceDays = graceText.toIntOrZero().coerceAtLeast(0),
                    maxFreezes = maxFreezesText.toIntOrZero().coerceAtLeast(0),
                    allowedLocationIDs = locationIds.toList(),
                    colorHex = colorHex.trim().ifBlank { "#0E7C6B" }, notes = notes.trim(), isActive = isActive
                )
            )
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Nome piano *", name, { name = it }, Modifier.weight(1.3f))
            IdDropdown("Tipo", type.name, PlanType.entries.map { it.name to it.title }, { type = PlanType.valueOf(it ?: "credits") }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Prezzo (€)", priceText, { priceText = it }, Modifier.weight(1f))
            if (type == PlanType.credits) {
                FormField("Numero ingressi", creditsText, { creditsText = it.replace(Regex("[^0-9]"), "").take(3) }, Modifier.weight(1f))
                FormField("Validità (giorni, 0 = illimitata)", validityText, { validityText = it.replace(Regex("[^0-9]"), "").take(4) }, Modifier.weight(1f))
            } else {
                FormField("Durata (giorni)", durationText, { durationText = it.replace(Regex("[^0-9]"), "").take(4) }, Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Giorni tolleranza", graceText, { graceText = it.replace(Regex("[^0-9]"), "").take(3) }, Modifier.weight(1f))
            FormField("Sospensioni massime", maxFreezesText, { maxFreezesText = it.replace(Regex("[^0-9]"), "").take(2) }, Modifier.weight(1f))
            FormField("Colore (hex)", colorHex, { colorHex = it }, Modifier.weight(1f))
        }
        FormField("Note", notes, { notes = it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(isActive, { isActive = it })
            Text("Piano attivo (vendibile)", fontSize = 12.sp)
        }
        Text("Sedi in cui è valido (nessuna = tutte le sedi)", fontSize = 11.sp, color = Palette.TextSecondary)
        data.locations.forEach { location ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable {
                    locationIds = if (location.id in locationIds) locationIds - location.id else locationIds + location.id
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = location.id in locationIds,
                    onCheckedChange = { checked -> locationIds = if (checked) locationIds + location.id else locationIds - location.id }
                )
                Text(location.name, fontSize = 12.sp)
            }
        }
        Text("Le modifiche al piano non cambiano gli abbonamenti già venduti (mantengono crediti e scadenza attuali).", fontSize = 11.sp, color = Palette.TextSecondary)
    }
}

@Composable
private fun StaffTab(controller: AppController) {
    val data = controller.data
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<StaffUser?>(null) }
    var deleteTarget by remember { mutableStateOf<StaffUser?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Staff (${data.staff.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            PrimaryButton("+ Nuovo operatore", { showNew = true })
        }
        if (data.staff.isEmpty()) {
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Nessun operatore registrato. Aggiungi titolare, reception o istruttori.")
            }
        }
        data.staff.forEach { user ->
            PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), padding = 12) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(user.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            Badge(user.role.title, Palette.Blue, Palette.BlueSoft)
                            if (!user.isActive) Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
                        }
                        Text(
                            "Sede: ${data.location(user.locationId)?.name ?: "Tutte le sedi"} • Creato il ${user.createdAt.shortDate()}",
                            fontSize = 12.sp, color = Palette.TextSecondary
                        )
                    }
                    SecondaryButton("Modifica", { editing = user })
                    Spacer(Modifier.width(6.dp))
                    SecondaryButton(if (user.isActive) "Disattiva" else "Riattiva", {
                        controller.mutate(if (user.isActive) "Operatore disattivato." else "Operatore riattivato.") { d ->
                            d.copy(staff = d.staff.map { if (it.id == user.id) it.copy(isActive = !it.isActive) else it })
                        }
                    })
                    Spacer(Modifier.width(6.dp))
                    DangerButton("Elimina", { deleteTarget = user })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showNew) {
        StaffDialog(initial = null, data = data, onDismiss = { showNew = false }) { user ->
            showNew = false
            controller.mutate("Operatore aggiunto.") { d -> d.copy(staff = d.staff + user) }
        }
    }
    editing?.let { user ->
        StaffDialog(initial = user, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Operatore aggiornato.") { d ->
                d.copy(staff = d.staff.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    deleteTarget?.let { user ->
        ConfirmDialog(
            title = "Eliminare l'operatore?",
            message = "Verrà eliminato ${user.name} dall'elenco dello staff. L'operazione non può essere annullata.",
            confirmText = "Elimina operatore",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Operatore eliminato.") { d -> d.copy(staff = d.staff.filter { it.id != user.id }) }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun StaffDialog(initial: StaffUser?, data: StoreData, onDismiss: () -> Unit, onSave: (StaffUser) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(initial?.role ?: StaffRole.receptionist) }
    var locationId by remember { mutableStateOf(initial?.locationId ?: data.settings.selectedLocationId ?: data.locations.firstOrNull()?.id) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    FormDialog(
        title = if (initial == null) "Nuovo operatore" else "Modifica operatore",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            val base = initial ?: StaffUser(name = name.trim(), role = role)
            onSave(base.copy(name = name.trim(), role = role, locationId = locationId, isActive = isActive))
        },
        width = 480
    ) {
        FormField("Nome e cognome *", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IdDropdown("Ruolo", role.name, StaffRole.entries.map { it.name to it.title }, { role = StaffRole.valueOf(it ?: "receptionist") }, Modifier.weight(1f))
            IdDropdown(
                "Sede",
                locationId,
                listOf<Pair<String?, String>>(null to "Tutte le sedi") + data.locations.map { it.id to it.name },
                { locationId = it },
                Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(isActive, { isActive = it })
            Text("Operatore attivo", fontSize = 12.sp)
        }
    }
}

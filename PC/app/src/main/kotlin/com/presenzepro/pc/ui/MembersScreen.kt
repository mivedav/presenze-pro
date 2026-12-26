package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.pc.core.AuditActions
import com.presenzepro.pc.core.CheckInKind
import com.presenzepro.pc.core.CheckInOps
import com.presenzepro.pc.core.Member
import com.presenzepro.pc.core.Membership
import com.presenzepro.pc.core.MembershipPlan
import com.presenzepro.pc.core.MembershipStatus
import com.presenzepro.pc.core.PaymentMethod
import com.presenzepro.pc.core.PlanType
import com.presenzepro.pc.core.StoreData
import com.presenzepro.pc.core.SubscriptionOps
import com.presenzepro.pc.core.canFreeze
import com.presenzepro.pc.core.daysRemaining
import com.presenzepro.pc.core.euro
import com.presenzepro.pc.core.expiryDescription
import com.presenzepro.pc.core.isUsable
import com.presenzepro.pc.core.now
import com.presenzepro.pc.core.shortDate
import com.presenzepro.pc.core.shortTime
import com.presenzepro.pc.core.startOfDay
import com.presenzepro.pc.core.status
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.random.Random

private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private data class MemberFormState(
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val email: String = "",
    val birthDate: String = "",
    val taxCode: String = "",
    val cardCode: String = "",
    val notes: String = "",
    val isActive: Boolean = true,
    val gdpr: Boolean = true,
    val marketing: Boolean = false,
    val allowedLocations: Set<String> = emptySet()
) {
    companion object {
        fun from(member: Member?): MemberFormState = if (member == null) MemberFormState() else MemberFormState(
            firstName = member.firstName, lastName = member.lastName, phone = member.phone,
            email = member.email, birthDate = member.birthDate?.shortDate() ?: "",
            taxCode = member.taxCode, cardCode = member.cardCode, notes = member.notes,
            isActive = member.isActive, gdpr = member.gdprConsent, marketing = member.marketingConsent,
            allowedLocations = member.allowedLocationIDs.toSet()
        )
    }
}

fun parseItalianDate(text: String): Long? = try {
    val clean = text.trim()
    if (clean.isEmpty()) null else LocalDate.parse(clean, dateFormatter).atStartOfDay().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
} catch (_: Exception) { null }

private fun statusColor(status: MembershipStatus): Pair<Color, Color> = when (status) {
    MembershipStatus.active -> Palette.Primary to Palette.PrimarySoft
    MembershipStatus.expiring -> Palette.Warning to Palette.WarningSoft
    MembershipStatus.exhausted, MembershipStatus.expired, MembershipStatus.cancelled -> Palette.Danger to Palette.DangerSoft
    MembershipStatus.suspended -> Palette.Blue to Palette.BlueSoft
}

@Composable
fun MembersScreen(controller: AppController) {
    val data = controller.data
    var search by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Member?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var showSell by remember { mutableStateOf(false) }
    var showSingle by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Member?>(null) }

    val filtered = data.members
        .filter { m ->
            search.isBlank() || listOf(m.firstName, m.lastName, m.cardCode, m.phone, m.email, m.taxCode)
                .any { it.contains(search.trim(), ignoreCase = true) }
        }
        .sortedBy { it.lastName.lowercase() }
    val selected = data.member(selectedId) ?: filtered.firstOrNull()

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PanelCard(modifier = Modifier.width(430.dp).fillMaxHeight(), padding = 14) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Iscritti (${data.members.size})", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    PrimaryButton("+ Nuovo", { showNew = true })
                }
                Spacer(Modifier.height(10.dp))
                FormField("Cerca per nome, tessera, telefono, email…", search, { search = it })
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    EmptyState(if (data.members.isEmpty()) "Nessun iscritto. Aggiungi il primo iscritto o importa una configurazione." else "Nessun iscritto corrisponde alla ricerca.")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { member ->
                            val active = SubscriptionOps.bestMembership(controller.data, member.id, null)
                            val isSelected = member.id == selected?.id
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(if (isSelected) Palette.PrimarySoft else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { selectedId = member.id }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .background(Palette.Primary, RoundedCornerShape(18.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(member.initials, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.fullName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (active != null) "Abbonamento attivo" else "Nessun abbonamento attivo",
                                        fontSize = 11.sp, color = if (active != null) Palette.Primary else Palette.TextSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (!member.isActive) Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
                                    else if (member.cardCode.isNotBlank()) Text(member.cardCode, fontSize = 10.sp, color = Palette.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        PanelCard(modifier = Modifier.weight(1f).fillMaxHeight(), padding = 18) {
            if (selected == null) {
                EmptyState("Seleziona un iscritto per vedere la scheda completa.")
            } else {
                MemberDetail(
                    data = data,
                    member = selected,
                    onEdit = { editing = selected },
                    onCheckIn = { tryCheckIn(controller, selected) },
                    onSell = { showSell = true },
                    onSingle = { showSingle = true },
                    onToggleActive = {
                        controller.mutate(if (selected.isActive) "Iscritto disattivato." else "Iscritto riattivato.") { d ->
                            d.copy(members = d.members.map { if (it.id == selected.id) it.copy(isActive = !it.isActive) else it })
                        }
                    },
                    onDelete = { deleteTarget = selected }
                )
            }
        }
    }

    if (showNew) {
        MemberDialog(initial = null, data = data, onDismiss = { showNew = false }) { member ->
            showNew = false
            controller.mutate("Iscritto aggiunto.") { d ->
                d.copy(members = d.members + member, audits = d.audits + auditEntry(d, "Nuovo iscritto", member.fullName))
            }
            selectedId = member.id
        }
    }
    editing?.let { member ->
        MemberDialog(initial = member, data = data, onDismiss = { editing = null }) { updated ->
            editing = null
            controller.mutate("Iscritto aggiornato.") { d ->
                d.copy(members = d.members.map { if (it.id == updated.id) updated else it })
            }
        }
    }
    if (showSell && selected != null) {
        SellMembershipDialog(data = data, member = selected, onDismiss = { showSell = false }) { plan, startDate, price, method, location ->
            showSell = false
            var soldName = ""
            val ok = controller.mutate { d ->
                val freshMember = d.member(selected.id) ?: selected
                val freshPlan = d.plan(plan.id) ?: plan
                val freshLocation = d.location(location.id) ?: location
                val sold = SubscriptionOps.sellMembership(d, freshMember, freshPlan, freshLocation, startDate, price, method, d.settings.operatorName)
                soldName = freshPlan.name
                sold.first
            }
            if (ok) controller.showInfo("Abbonamento '${plan.name}' venduto a ${selected.fullName}.")
        }
    }
    if (showSingle && selected != null) {
        SingleEntryDialog(data = data, member = selected, onDismiss = { showSingle = false }) { guestName, amount, method, location ->
            showSingle = false
            controller.mutate("Ingresso singolo registrato.") { d ->
                val memberOrNull = if (guestName.isBlank()) d.member(selected.id) else null
                val loc = d.location(location.id) ?: location
                CheckInOps.sellSingleEntry(d, memberOrNull, guestName, loc, amount, method, d.settings.operatorName).first
            }
        }
    }
    deleteTarget?.let { member ->
        ConfirmDialog(
            title = "Eliminare l'iscritto?",
            message = "Verranno eliminati ${member.fullName} e i relativi abbonamenti, ingressi, pagamenti e prenotazioni. L'operazione non può essere annullata.",
            confirmText = "Elimina iscritto",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                controller.mutate("Iscritto eliminato.") { d ->
                    val membershipIds = d.memberships.filter { it.memberId == member.id }.map { it.id }.toSet()
                    d.copy(
                        members = d.members.filter { it.id != member.id },
                        memberships = d.memberships.filter { it.memberId != member.id },
                        checkIns = d.checkIns.filter { it.memberId != member.id },
                        payments = d.payments.filter { it.memberId != member.id && it.membershipId !in membershipIds },
                        bookings = d.bookings.filter { it.memberId != member.id }
                    )
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

private fun auditEntry(d: StoreData, action: String, details: String) =
    com.presenzepro.pc.core.AuditLog(date = now(), actor = d.settings.operatorName, action = action, details = details)

private fun tryCheckIn(controller: AppController, member: Member) {
    val data = controller.data
    val location = data.location(data.settings.selectedLocationId) ?: data.locations.firstOrNull()
    if (location == null) {
        controller.showError("Nessuna sede disponibile: crea una sede nelle Impostazioni.")
        return
    }
    var consumedMessage = ""
    val ok = controller.mutate { d ->
        val freshMember = d.member(member.id) ?: member
        val loc = d.location(location.id) ?: location
        val result = CheckInOps.checkIn(
            d, freshMember, loc, null,
            blockDuplicates = d.settings.blockDuplicateCheckIn,
            operatorName = d.settings.operatorName
        )
        val membership = result.first.membership(result.second.membershipId)
        val plan = d.plan(membership?.planId)
        consumedMessage = if (plan?.type == PlanType.credits) {
            "Crediti residui: ${membership?.creditsRemaining}"
        } else {
            "Abbonamento a tempo valido"
        }
        result.first
    }
    if (ok) controller.showInfo("Check-in registrato per ${member.fullName} — $consumedMessage")
}

private fun StoreData.membership(id: String?): Membership? = memberships.firstOrNull { it.id == id }

@Composable
private fun MemberDetail(
    data: StoreData,
    member: Member,
    onEdit: () -> Unit,
    onCheckIn: () -> Unit,
    onSell: () -> Unit,
    onSingle: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val at = now()
    val memberships = data.memberships.filter { it.memberId == member.id }.sortedByDescending { it.startDate }
    val payments = data.payments.filter { it.memberId == member.id }.sortedByDescending { it.date }
    val checkIns = data.checkIns.filter { it.memberId == member.id }.sortedByDescending { it.date }
    val bookings = data.bookings.filter { it.memberId == member.id }.sortedByDescending { it.createdAt }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.background(Palette.Primary, RoundedCornerShape(28.dp)).padding(horizontal = 15.dp, vertical = 12.dp)
            ) { Text(member.initials, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(member.fullName, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    listOf(
                        member.cardCode.takeIf { it.isNotBlank() }?.let { "Tessera $it" },
                        member.phone.takeIf { it.isNotBlank() },
                        member.email.takeIf { it.isNotBlank() }
                    ).filterNotNull().joinToString(" • ").ifEmpty { "Nessun contatto registrato" },
                    fontSize = 12.sp, color = Palette.TextSecondary
                )
            }
            if (member.isActive) Badge("Attivo") else Badge("Disattivo", Palette.Danger, Palette.DangerSoft)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Check-in", onCheckIn)
            PrimaryButton("Nuovo abbonamento", onSell)
            SecondaryButton("Ingresso singolo", onSingle)
            SecondaryButton("Modifica", onEdit)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(if (member.isActive) "Disattiva" else "Riattiva", onToggleActive)
            DangerButton("Elimina", onDelete)
        }
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            LabelValue("Nato il", member.birthDate?.shortDate() ?: "—")
            LabelValue("Codice fiscale", member.taxCode.ifBlank { "—" })
            LabelValue("GDPR", if (member.gdprConsent) "Sì" else "No")
            LabelValue("Marketing", if (member.marketingConsent) "Sì" else "No")
            LabelValue("Sedi", if (member.allowedLocationIDs.isEmpty()) "Tutte" else member.allowedLocationIDs.mapNotNull { data.location(it)?.name }.joinToString(", "))
        }
        if (member.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            LabelValue("Note", member.notes)
        }

        SectionTitle("Abbonamenti (${memberships.size})")
        if (memberships.isEmpty()) Text("Nessun abbonamento.", fontSize = 12.sp, color = Palette.TextSecondary)
        memberships.forEach { m ->
            val plan = data.plan(m.planId)
            val status = m.status(plan, at)
            val (fg, bg) = statusColor(status)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(plan?.name ?: "Abbonamento", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        buildString {
                            append(if (plan?.type == PlanType.time) "Ingressi illimitati" else "${m.creditsRemaining} ingressi residui")
                            append(" • ${m.expiryDescription(at)}")
                            append(" • ${m.pricePaid.euro()}")
                        },
                        fontSize = 11.sp, color = Palette.TextSecondary
                    )
                }
                Badge(status.title, fg, bg)
            }
        }

        SectionTitle("Pagamenti (${payments.size})")
        if (payments.isEmpty()) Text("Nessun pagamento.", fontSize = 12.sp, color = Palette.TextSecondary)
        payments.take(8).forEach { p ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text("${p.date.shortDate()}  ${p.receiptNumber}", fontSize = 12.sp, color = Palette.TextSecondary, modifier = Modifier.width(200.dp))
                Text(p.kindDescription, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(p.method.title, fontSize = 12.sp, color = Palette.TextSecondary, modifier = Modifier.width(80.dp))
                Text(p.amount.euro(), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        SectionTitle("Ultimi ingressi (${checkIns.size})")
        if (checkIns.isEmpty()) Text("Nessun ingresso registrato.", fontSize = 12.sp, color = Palette.TextSecondary)
        checkIns.take(6).forEach { c ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text("${c.date.shortDate()} ${c.date.shortTime()}", fontSize = 12.sp, color = Palette.TextSecondary, modifier = Modifier.width(150.dp))
                Text(c.kind.title, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(data.location(c.locationId)?.name ?: "", fontSize = 12.sp, color = Palette.TextSecondary)
            }
        }

        if (bookings.isNotEmpty()) {
            SectionTitle("Prenotazioni corsi (${bookings.size})")
            bookings.take(5).forEach { b ->
                val session = data.session(b.sessionId)
                val course = data.course(session?.courseId)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${course?.name ?: "Corso"} — ${session?.startDate?.let { "${it.shortDate()} ${it.shortTime()}" } ?: "—"}",
                        fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    Badge(b.status.title)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MemberDialog(
    initial: Member?,
    data: StoreData,
    onDismiss: () -> Unit,
    onSave: (Member) -> Unit
) {
    var form by remember(initial?.id) { mutableStateOf(MemberFormState.from(initial)) }
    FormDialog(
        title = if (initial == null) "Nuovo iscritto" else "Modifica iscritto",
        onDismiss = onDismiss,
        confirmText = "Salva",
        confirmEnabled = form.firstName.isNotBlank() && form.lastName.isNotBlank(),
        onConfirm = {
            val birth = if (form.birthDate.isBlank()) null else parseItalianDate(form.birthDate)
            if (form.birthDate.isNotBlank() && birth == null) {
                // data non valida: non salvare
            } else {
                val base = initial ?: Member(
                    firstName = form.firstName.trim(), lastName = form.lastName.trim(),
                    cardCode = if (form.cardCode.isBlank()) "T-${Random.nextInt(1000, 9999)}" else form.cardCode.trim()
                )
                onSave(
                    base.copy(
                        firstName = form.firstName.trim(), lastName = form.lastName.trim(),
                        phone = form.phone.trim(), email = form.email.trim(), birthDate = birth,
                        taxCode = form.taxCode.trim(), cardCode = form.cardCode.trim().ifEmpty { base.cardCode },
                        notes = form.notes, isActive = form.isActive, gdprConsent = form.gdpr,
                        marketingConsent = form.marketing, allowedLocationIDs = form.allowedLocations.toList()
                    )
                )
            }
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Nome *", form.firstName, { form = form.copy(firstName = it) }, Modifier.weight(1f))
            FormField("Cognome *", form.lastName, { form = form.copy(lastName = it) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Telefono", form.phone, { form = form.copy(phone = it) }, Modifier.weight(1f))
            FormField("Email", form.email, { form = form.copy(email = it) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Data di nascita (gg/mm/aaaa)", form.birthDate, { form = form.copy(birthDate = it) }, Modifier.weight(1f))
            FormField("Codice fiscale", form.taxCode, { form = form.copy(taxCode = it) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Codice tessera", form.cardCode, { form = form.copy(cardCode = it) }, Modifier.weight(1f))
            Column(modifier = Modifier.weight(1f)) {
                Text("Sedi abilitate (nessuna = tutte)", fontSize = 11.sp, color = Palette.TextSecondary)
                data.locations.forEach { location ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            form = form.copy(
                                allowedLocations = if (location.id in form.allowedLocations) form.allowedLocations - location.id
                                else form.allowedLocations + location.id
                            )
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = location.id in form.allowedLocations,
                            onCheckedChange = { checked ->
                                form = form.copy(
                                    allowedLocations = if (checked) form.allowedLocations + location.id else form.allowedLocations - location.id
                                )
                            }
                        )
                        Text(location.name, fontSize = 12.sp)
                    }
                }
            }
        }
        FormField("Note", form.notes, { form = form.copy(notes = it) }, singleLine = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(form.isActive, { form = form.copy(isActive = it) }); Text("Iscritto attivo", fontSize = 12.sp)
            Spacer(Modifier.width(12.dp))
            Checkbox(form.gdpr, { form = form.copy(gdpr = it) }); Text("Consenso GDPR", fontSize = 12.sp)
            Spacer(Modifier.width(12.dp))
            Checkbox(form.marketing, { form = form.copy(marketing = it) }); Text("Consenso marketing", fontSize = 12.sp)
        }
    }
}

@Composable
fun SellMembershipDialog(
    data: StoreData,
    member: Member,
    onDismiss: () -> Unit,
    onConfirm: (MembershipPlan, Long, Double, PaymentMethod, com.presenzepro.pc.core.Location) -> Unit
) {
    val defaultLocation = data.location(data.settings.selectedLocationId) ?: data.locations.firstOrNull()
    var planId by remember { mutableStateOf(data.plans.firstOrNull { it.isActive }?.id ?: data.plans.firstOrNull()?.id) }
    var locationId by remember { mutableStateOf(defaultLocation?.id) }
    var priceText by remember { mutableStateOf((data.plans.firstOrNull { it.isActive } ?: data.plans.firstOrNull())?.price?.let { String.format(java.util.Locale.ITALY, "%.2f", it) } ?: "0") }
    var startText by remember { mutableStateOf(now().startOfDay().shortDate()) }
    var method by remember { mutableStateOf(PaymentMethod.cash) }
    val plan = data.plan(planId)
    val location = data.location(locationId)
    val start = parseItalianDate(startText)
    FormDialog(
        title = "Nuovo abbonamento per ${member.fullName}",
        onDismiss = onDismiss,
        confirmText = "Vendi abbonamento",
        confirmEnabled = plan != null && location != null && start != null,
        onConfirm = { if (plan != null && location != null && start != null) onConfirm(plan, start, priceText.toDoubleOrZero(), method, location) }
    ) {
        if (data.plans.isEmpty() || data.locations.isEmpty()) {
            Text("Per vendere un abbonamento servono almeno un piano e una sede.", fontSize = 13.sp, color = Palette.Danger)
        }
        IdDropdown(
            "Piano", planId,
            data.plans.map { it.id to "${it.name} — ${it.price.euro()} (${it.typeDescription})" },
            { id ->
                planId = id
                data.plan(id)?.let { priceText = String.format(java.util.Locale.ITALY, "%.2f", it.price) }
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IdDropdown("Sede di acquisto", locationId, data.locations.map { it.id to it.name }, { locationId = it }, Modifier.weight(1f))
            FormField("Data inizio (gg/mm/aaaa)", startText, { startText = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("Prezzo (€)", priceText, { priceText = it }, Modifier.weight(1f))
            IdDropdown("Metodo di pagamento", method.name, PaymentMethod.entries.map { it.name to it.title }, { method = PaymentMethod.valueOf(it!!) }, Modifier.weight(1f))
        }
        if (plan != null) {
            Text(
                if (plan.type == PlanType.credits) "Include ${plan.credits} ingressi" + if (plan.validityDays > 0) ", validi ${plan.validityDays} giorni." else "."
                else "Accesso illimitato per ${plan.durationDays} giorni.",
                fontSize = 12.sp, color = Palette.TextSecondary
            )
        }
        Text("Verrà registrato automaticamente il pagamento con numero ricevuta.", fontSize = 11.sp, color = Palette.TextSecondary)
    }
}

@Composable
fun SingleEntryDialog(
    data: StoreData,
    member: Member?,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, PaymentMethod, com.presenzepro.pc.core.Location) -> Unit
) {
    val defaultLocation = data.location(data.settings.selectedLocationId) ?: data.locations.firstOrNull()
    var locationId by remember { mutableStateOf(defaultLocation?.id) }
    val location = data.location(locationId)
    var amountText by remember { mutableStateOf(String.format(java.util.Locale.ITALY, "%.2f", defaultLocation?.singleEntryPrice ?: 10.0)) }
    var guestName by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.cash) }
    FormDialog(
        title = "Ingresso singolo",
        onDismiss = onDismiss,
        confirmText = "Registra ingresso",
        confirmEnabled = location != null && (member != null || guestName.isNotBlank()),
        onConfirm = { location?.let { onConfirm(guestName.trim(), amountText.toDoubleOrZero(), method, it) } }
    ) {
        if (data.locations.isEmpty()) Text("Crea prima una sede nelle Impostazioni.", fontSize = 13.sp, color = Palette.Danger)
        Text(
            if (member != null) "Intestato a ${member.fullName}. Lascia vuoto il nome ospite per addebitare all'iscritto."
            else "Inserisci il nome dell'ospite.",
            fontSize = 12.sp, color = Palette.TextSecondary
        )
        FormField("Nome ospite (opzionale se iscritto)", guestName, { guestName = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IdDropdown("Sede", locationId, data.locations.map { it.id to it.name }, {
                locationId = it
                data.location(it)?.let { loc -> amountText = String.format(java.util.Locale.ITALY, "%.2f", loc.singleEntryPrice) }
            }, Modifier.weight(1f))
            FormField("Importo (€)", amountText, { amountText = it }, Modifier.weight(1f))
            IdDropdown("Metodo", method.name, PaymentMethod.entries.map { it.name to it.title }, { method = PaymentMethod.valueOf(it!!) }, Modifier.weight(1f))
        }
    }
}

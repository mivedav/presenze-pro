package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
fun CheckInScreen(controller: AppController) {
    val data = controller.data
    val at = now()
    var search by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    var showSingle by remember { mutableStateOf(false) }

    val location = data.location(data.settings.selectedLocationId)?.takeIf { it.isActive }
        ?: data.locations.firstOrNull { it.isActive }
        ?: data.locations.firstOrNull()

    if (location == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTitle("Check-in", "Nessuna sede configurata")
            PanelCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState("Aggiungi una sede nelle Impostazioni per iniziare a registrare gli ingressi.")
            }
        }
        return
    }

    val query = search.trim().lowercase()
    val activeMembers = data.members.filter { it.isActive }
    val filteredMembers = if (query.isEmpty()) activeMembers else activeMembers.filter { m ->
        m.fullName.lowercase().contains(query) || m.phone.lowercase().contains(query) ||
            m.cardCode.lowercase().contains(query) || m.email.lowercase().contains(query)
    }.sortedBy { it.lastName.lowercase() }
    val selected = data.member(selectedMemberId)
    val todayCheckIns = CheckInOps.checkInsToday(data.checkIns, location.id, at)
    val todaySingleRevenue = data.checkIns.filter {
        it.kind == CheckInKind.singleEntry && it.date.sameDay(at) && it.locationId == location.id
    }.sumOf { it.amountPaid }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle("Check-in", "Registra ingressi e ingressi singoli") {
            IdDropdown(
                "Sede operativa",
                location.id,
                data.locations.map { it.id to it.name },
                { id -> if (id != null) controller.mutate { d -> d.copy(settings = d.settings.copy(selectedLocationId = id)) } },
                Modifier.width(220.dp)
            )
            SecondaryButton("Ingresso singolo / ospite", { showSingle = true })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Ingressi di oggi", todayCheckIns.size.toString(), location.name, Palette.Primary, Modifier.weight(1f))
            KpiCard("Incasso ingressi singoli", todaySingleRevenue.euro(), "Oggi in questa sede", Palette.Blue, Modifier.weight(1f))
            KpiCard("Iscritti attivi", activeMembers.size.toString(), "Selezionabili per il check-in", Palette.PrimaryDark, Modifier.weight(1f))
            KpiCard("Ingresso singolo", location.singleEntryPrice.euro(), "Tariffa della sede", Palette.Purple, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PanelCard(modifier = Modifier.weight(1.05f).fillMaxHeight(), padding = 14) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(Palette.PrimarySoft, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(10.dp).background(Palette.Primary, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(location.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                location.fullAddress.ifBlank { location.openingHours.ifBlank { "Sede operativa" } },
                                fontSize = 11.sp, color = Palette.TextSecondary
                            )
                        }
                        Text("Ingresso singolo ${location.singleEntryPrice.euro()}", fontSize = 11.sp, color = Palette.PrimaryDark, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(10.dp))
                    FormField("Cerca per nome, telefono, email o tessera", search, { search = it })
                    Spacer(Modifier.height(8.dp))
                    Text("Seleziona iscritto (${filteredMembers.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Palette.TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    if (filteredMembers.isEmpty()) {
                        EmptyState(if (activeMembers.isEmpty()) "Nessun iscritto attivo. Aggiungi iscritti dalla sezione Iscritti." else "Nessun iscritto corrisponde alla ricerca.")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredMembers, key = { it.id }) { member ->
                                val membership = SubscriptionOps.bestMembership(data, member.id, location.id, at)
                                val plan = data.plan(membership?.planId)
                                val checkedIn = CheckInOps.hasCheckedInToday(data.checkIns, member.id, location.id, at)
                                val isSelected = member.id == selectedMemberId
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(if (isSelected) Palette.PrimarySoft else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(1.dp, if (isSelected) Palette.Primary.copy(alpha = 0.4f) else Palette.Border, RoundedCornerShape(8.dp))
                                        .clickable { selectedMemberId = member.id }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.size(34.dp).background(Palette.Primary, CircleShape),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) { Text(member.initials, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.fullName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            if (membership != null) {
                                                val credits = if (plan?.type == PlanType.credits) " • ${membership.creditsRemaining} ingressi" else ""
                                                "${plan?.name ?: "Abbonamento"}$credits • ${membership.expiryDescription(at)}"
                                            } else "Nessun abbonamento valido per questa sede",
                                            fontSize = 11.sp,
                                            color = if (membership != null) Palette.TextSecondary else Palette.Danger
                                        )
                                    }
                                    if (checkedIn) Badge("Già entrato oggi", Palette.Primary, Palette.PrimarySoft)
                                    if (member.cardCode.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(member.cardCode, fontSize = 10.sp, color = Palette.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PanelCard(modifier = Modifier.fillMaxWidth(), padding = 16) {
                    if (selected == null) {
                        EmptyState("Seleziona un iscritto dalla lista per registrare il check-in, oppure usa Ingresso singolo / ospite.")
                    } else {
                        val membership = SubscriptionOps.bestMembership(data, selected.id, location.id, at)
                        val plan = data.plan(membership?.planId)
                        val membershipStatus = membership?.status(plan, at)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    modifier = Modifier.size(44.dp).background(Palette.Primary, CircleShape),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) { Text(selected.initials, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selected.fullName, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        listOf(selected.cardCode.ifBlank { "—" }, selected.phone.ifBlank { "—" })
                                            .joinToString(" • "),
                                        fontSize = 12.sp, color = Palette.TextSecondary
                                    )
                                }
                                if (membershipStatus != null) {
                                    val (fg, bg) = statusBadgeColors(membershipStatus)
                                    Badge(membershipStatus.title, fg, bg)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (membership == null) {
                                Text(
                                    "Nessun abbonamento attivo valido per ${location.name}. Puoi vendere un abbonamento dalla sezione Abbonamenti o registrare un ingresso singolo.",
                                    fontSize = 12.sp, color = Palette.Warning
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    LabelValue("Piano", plan?.name ?: "—")
                                    LabelValue(
                                        "Residuo",
                                        if (plan?.type == PlanType.time) "Illimitato" else "${membership.creditsRemaining} ingressi"
                                    )
                                    LabelValue("Scadenza", membership.expiryDescription(at))
                                    LabelValue("Sede acquisto", data.location(membership.purchasedAtLocationId)?.name ?: "—")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Registra check-in", {
                                    registerCheckIn(controller, selected, location)
                                }, enabled = membership != null)
                            }
                            if (data.settings.blockDuplicateCheckIn) {
                                Spacer(Modifier.height(6.dp))
                                Text("Il blocco doppio ingresso nello stesso giorno è attivo (Impostazioni).", fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                        }
                    }
                }
                PanelCard(modifier = Modifier.fillMaxWidth().weight(1f), padding = 14) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Ingressi di oggi — ${location.name}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${todayCheckIns.size} registrati", fontSize = 12.sp, color = Palette.TextSecondary)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (todayCheckIns.isEmpty()) {
                            EmptyState("Nessun ingresso registrato oggi in questa sede.")
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(todayCheckIns, key = { it.id }) { c ->
                                    val member = data.member(c.memberId)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(c.date.shortTime(), fontSize = 12.sp, color = Palette.Primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(52.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member?.fullName ?: c.note.ifEmpty { "Ospite" }, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                            Text(
                                                buildString {
                                                    append(c.kind.title)
                                                    if (c.kind == CheckInKind.singleEntry) append(" • ${c.amountPaid.euro()}")
                                                    if (c.operatorName.isNotBlank()) append(" • ${c.operatorName}")
                                                },
                                                fontSize = 10.sp, color = Palette.TextSecondary
                                            )
                                        }
                                        if (c.kind == CheckInKind.singleEntry) Badge("Singolo", Palette.Blue, Palette.BlueSoft)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showSingle) {
        SingleEntryDialog(data = data, member = null, onDismiss = { showSingle = false }) { guestName, amount, method, loc ->
            showSingle = false
            val ok = controller.mutate("Ingresso singolo registrato.") { d ->
                CheckInOps.sellSingleEntry(d, null, guestName, d.location(loc.id) ?: loc, amount, method, d.settings.operatorName).first
            }
            if (ok) controller.showInfo("Ingresso singolo registrato per $guestName (${amount.euro()}).")
        }
    }
}

private fun registerCheckIn(controller: AppController, member: Member, location: Location) {
    var message = ""
    val ok = controller.mutate { d ->
        val freshMember = d.member(member.id) ?: member
        val loc = d.location(location.id) ?: location
        val result = CheckInOps.checkIn(
            d, freshMember, loc, null,
            blockDuplicates = d.settings.blockDuplicateCheckIn,
            operatorName = d.settings.operatorName
        )
        val membership = result.first.memberships.firstOrNull { it.id == result.second.membershipId }
        val plan = d.plan(membership?.planId)
        message = if (plan?.type == PlanType.credits) "Crediti residui: ${membership?.creditsRemaining}" else "Abbonamento a tempo valido"
        result.first
    }
    if (ok) controller.showInfo("Check-in registrato per ${member.fullName} — $message")
}

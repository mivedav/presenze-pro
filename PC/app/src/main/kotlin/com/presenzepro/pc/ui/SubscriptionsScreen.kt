package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import java.util.Locale

private enum class MembershipFilter(val label: String) {
    ALL("Tutte"),
    ACTIVE("Attivi"),
    EXPIRING("In scadenza"),
    EXPIRED("Scaduti"),
    EXHAUSTED("Esauriti"),
    SUSPENDED("Sospesi"),
    CANCELLED("Annullati")
}

@Composable
fun SubscriptionsScreen(controller: AppController) {
    val data = controller.data
    val at = now()
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MembershipFilter.ALL) }
    var showSell by remember { mutableStateOf(false) }
    var targetAction by remember { mutableStateOf<Triple<Membership, String, (() -> Unit)?>?>(null) }

    val rows = data.memberships.mapNotNull { m ->
        val member = data.member(m.memberId) ?: return@mapNotNull null
        val plan = data.plan(m.planId)
        val status = m.status(plan, at)
        Triple(m, member, status)
    }.filter { (m, member, status) ->
        val matchesFilter = when (filter) {
            MembershipFilter.ALL -> true
            MembershipFilter.ACTIVE -> status == MembershipStatus.active
            MembershipFilter.EXPIRING -> status == MembershipStatus.expiring
            MembershipFilter.EXPIRED -> status == MembershipStatus.expired
            MembershipFilter.EXHAUSTED -> status == MembershipStatus.exhausted
            MembershipFilter.SUSPENDED -> status == MembershipStatus.suspended
            MembershipFilter.CANCELLED -> status == MembershipStatus.cancelled
        }
        val query = search.trim()
        matchesFilter && (query.isBlank() || listOf(
            member.fullName, member.cardCode, data.plan(m.planId)?.name ?: ""
        ).any { it.contains(query, ignoreCase = true) })
    }.sortedByDescending { it.first.startDate }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle(
            "Abbonamenti",
            "${data.memberships.size} abbonamenti registrati • ${rows.size} visualizzati"
        ) {
            PrimaryButton("+ Vendi abbonamento", { showSell = true }, enabled = data.members.isNotEmpty() && data.plans.isNotEmpty())
        }
        PanelCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FormField("Cerca iscritto, tessera o piano…", search, { search = it }, Modifier.width(380.dp))
                    Spacer(Modifier.weight(1f))
                    Text("Stato", fontSize = 11.sp, color = Palette.TextSecondary)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MembershipFilter.entries.forEach { f ->
                        val count = data.memberships.count { m ->
                            val status = m.status(data.plan(m.planId), at)
                            when (f) {
                                MembershipFilter.ALL -> true
                                MembershipFilter.ACTIVE -> status == MembershipStatus.active
                                MembershipFilter.EXPIRING -> status == MembershipStatus.expiring
                                MembershipFilter.EXPIRED -> status == MembershipStatus.expired
                                MembershipFilter.EXHAUSTED -> status == MembershipStatus.exhausted
                                MembershipFilter.SUSPENDED -> status == MembershipStatus.suspended
                                MembershipFilter.CANCELLED -> status == MembershipStatus.cancelled
                            }
                        }
                        FilterChip("${f.label} ($count)", filter == f) { filter = f }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (rows.isEmpty()) {
                    EmptyState(
                        if (data.memberships.isEmpty()) "Nessun abbonamento registrato. Vendi il primo abbonamento o importa una configurazione."
                        else "Nessun abbonamento corrisponde ai filtri selezionati."
                    )
                } else {
                    TableHeaderRow(listOf(
                        "Iscritto" to 1.3f, "Piano" to 1.1f, "Stato" to 0.9f, "Residuo" to 1.0f,
                        "Scadenza" to 1.1f, "Prezzo" to 0.7f, "Acquisto" to 1.0f
                    ))
                    rows.forEach { (m, member, status) ->
                        val plan = data.plan(m.planId)
                        val (fg, bg) = statusBadgeColors(status)
                        TableRow(listOf(
                            "${member.fullName}${if (member.cardCode.isBlank()) "" else " • ${member.cardCode}"}" to 1.3f,
                            (plan?.name ?: "—") to 1.1f,
                            status.title to 0.9f,
                            (if (plan?.type == PlanType.time) "Illimitato" else "${m.creditsRemaining} ingressi") to 1.0f,
                            m.expiryDescription(at) to 1.1f,
                            m.pricePaid.euro() to 0.7f,
                            "${m.startDate.shortDate()}${data.location(m.purchasedAtLocationId)?.let { "\n${it.name}" } ?: ""}" to 1.0f
                        ))
                        // Badge + azioni sovrapposti alla riga tramite una riga dedicata compatta.
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Badge(status.title, fg, bg)
                            if (status == MembershipStatus.suspended) {
                                Badge("Sospeso dal ${m.suspendedAt?.shortDate() ?: "—"}", Palette.Blue, Palette.BlueSoft)
                            }
                            if (plan?.type == PlanType.credits) {
                                Badge("Crediti: ${m.creditsRemaining}", Palette.PrimaryDark, Palette.PrimarySoft)
                            }
                            Spacer(Modifier.weight(1f))
                            if (m.canFreeze(plan) || m.isSuspended) {
                                if (m.isSuspended) {
                                    LinkButton("Riattiva") {
                                        controller.mutate("Abbonamento riattivato.") { d ->
                                            val fresh = d.memberships.firstOrNull { it.id == m.id } ?: m
                                            SubscriptionOps.unfreeze(d, fresh, d.settings.operatorName)
                                        }
                                    }
                                } else {
                                    LinkButton("Sospendi") {
                                        controller.mutate("Abbonamento sospeso.") { d ->
                                            val fresh = d.memberships.firstOrNull { it.id == m.id } ?: m
                                            SubscriptionOps.freeze(d, fresh, d.settings.operatorName)
                                        }
                                    }
                                }
                            } else if (!m.isSuspended && plan != null && plan.type == PlanType.time) {
                                Text("Sospensioni: ${m.freezeCount}/${plan.maxFreezes}", fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                            if (!m.isCancelled) {
                                LinkButton("Annulla", color = Palette.Danger) {
                                    targetAction = Triple(m, "cancel") {
                                        controller.mutate("Abbonamento annullato.") { d ->
                                            val fresh = d.memberships.firstOrNull { it.id == m.id } ?: m
                                            SubscriptionOps.cancel(d, fresh, d.settings.operatorName)
                                        }
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 10.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Palette.Border))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showSell) {
        SellMembershipAnyDialog(data = data, onDismiss = { showSell = false }) { member, plan, startDate, price, method, location ->
            showSell = false
            var soldPlanName = plan.name
            val ok = controller.mutate { d ->
                val freshMember = d.member(member.id) ?: member
                val freshPlan = d.plan(plan.id) ?: plan
                val freshLocation = d.location(location.id) ?: location
                soldPlanName = freshPlan.name
                SubscriptionOps.sellMembership(d, freshMember, freshPlan, freshLocation, startDate, price, method, d.settings.operatorName).first
            }
            if (ok) controller.showInfo("Abbonamento '$soldPlanName' venduto a ${member.fullName}.")
        }
    }
    targetAction?.let { (membership, _, action) ->
        val memberName = data.member(membership.memberId)?.fullName ?: "Iscritto"
        ConfirmDialog(
            title = "Annullare l'abbonamento?",
            message = "L'abbonamento di $memberName verrà segnato come annullato. Gli ingressi già registrati restano nello storico.",
            confirmText = "Annulla abbonamento",
            destructive = true,
            onConfirm = { targetAction = null; action?.invoke() },
            onDismiss = { targetAction = null }
        )
    }
}

@Composable
private fun SellMembershipAnyDialog(
    data: StoreData,
    onDismiss: () -> Unit,
    onConfirm: (Member, MembershipPlan, Long, Double, PaymentMethod, Location) -> Unit
) {
    var memberQuery by remember { mutableStateOf("") }
    var memberId by remember { mutableStateOf<String?>(null) }
    var planId by remember { mutableStateOf(data.plans.firstOrNull { it.isActive }?.id ?: data.plans.firstOrNull()?.id) }
    val defaultLocation = data.location(data.settings.selectedLocationId) ?: data.locations.firstOrNull()
    var locationId by remember { mutableStateOf(defaultLocation?.id) }
    var startText by remember { mutableStateOf(now().startOfDay().shortDate()) }
    var priceText by remember {
        mutableStateOf(String.format(Locale.ITALY, "%.2f", data.plan(planId)?.price ?: 0.0))
    }
    var method by remember { mutableStateOf(PaymentMethod.cash) }
    val member = data.member(memberId)
    val plan = data.plan(planId)
    val location = data.location(locationId)
    val start = parseItalianDate(startText)
    val candidates = data.members.filter { m ->
        memberId == m.id || (memberQuery.isBlank() || listOf(m.firstName, m.lastName, m.cardCode, m.phone)
            .any { it.contains(memberQuery.trim(), ignoreCase = true) })
    }.sortedBy { it.lastName.lowercase() }

    FormDialog(
        title = "Vendi abbonamento",
        onDismiss = onDismiss,
        confirmText = "Vendi e registra pagamento",
        confirmEnabled = member != null && plan != null && location != null && start != null,
        onConfirm = {
            if (member != null && plan != null && location != null && start != null) {
                onConfirm(member, plan, start, priceText.toDoubleOrZero(), method, location)
            }
        }
    ) {
        if (data.plans.isEmpty() || data.locations.isEmpty()) {
            Text("Per vendere un abbonamento servono almeno un piano e una sede (Impostazioni).", fontSize = 13.sp, color = Palette.Danger)
        }
        FormField("Cerca iscritto per nome, tessera o telefono", memberQuery, { memberQuery = it })
        IdDropdown(
            "Iscritto",
            memberId,
            listOf<Pair<String?, String>>(null to "Seleziona iscritto…") + candidates.map { it.id to "${it.fullName}${if (it.cardCode.isBlank()) "" else " • ${it.cardCode}"}" },
            { memberId = it }
        )
        IdDropdown(
            "Piano",
            planId,
            data.plans.map { it.id to "${it.name} — ${it.price.euro()} (${it.typeDescription})" },
            { id ->
                planId = id
                data.plan(id)?.let { priceText = String.format(Locale.ITALY, "%.2f", it.price) }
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
                if (plan.type == PlanType.credits) {
                    "Include ${plan.credits} ingressi" + if (plan.validityDays > 0) ", validi ${plan.validityDays} giorni." else "."
                } else {
                    "Accesso illimitato per ${plan.durationDays} giorni."
                },
                fontSize = 12.sp, color = Palette.TextSecondary
            )
        }
        Text("Verrà registrato automaticamente il pagamento con numero ricevuta.", fontSize = 11.sp, color = Palette.TextSecondary)
    }
}

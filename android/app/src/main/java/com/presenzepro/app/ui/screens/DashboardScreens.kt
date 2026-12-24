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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.isToday
import com.presenzepro.app.core.longDate
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.creditsDescription
import com.presenzepro.app.domain.displayName
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.isFull
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import com.presenzepro.app.domain.kindDescription
import com.presenzepro.app.domain.occupancyText
import com.presenzepro.app.domain.planName
import com.presenzepro.app.domain.status
import com.presenzepro.app.domain.title
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.ReportingService
import com.presenzepro.app.services.SubscriptionService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.LocationPicker
import com.presenzepro.app.ui.components.RevenueBarChart
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.StatCard
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint
import java.time.Instant
import java.time.ZoneId

private data class DashboardAlert(
    val id: String,
    val memberId: String?,
    val title: String,
    val subtitle: String,
    val color: Color,
    val icon: ImageVector
)

@Composable
fun DashboardScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onOpenMember: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenDetail: (DashboardDetailKind) -> Unit,
    onNewMember: () -> Unit,
    onSellEntry: () -> Unit,
    onSellMembership: () -> Unit
) {
    val selectedLocationId = settings.selectedLocationId
    val today = now()

    fun matches(locationId: String?): Boolean =
        selectedLocationId == null || locationId == selectedLocationId

    val todayPayments = data.payments.filter { it.date.isToday() && matches(it.locationId) }
    val todayRevenue = todayPayments.sumOf { it.amount }
    val todayCheckIns = CheckInService.checkInsToday(data.checkIns, selectedLocationId, today)

    val activeMemberships = data.memberships.filter { membership ->
        val plan = data.planOf(membership)
        if (!membership.isUsable(plan, today)) return@filter false
        if (selectedLocationId != null) membership.isValidFor(plan, selectedLocationId) else true
    }
    val expiringMemberships = SubscriptionService.expiring(
        memberships = data.memberships,
        plans = data.plans,
        withinDays = settings.leadDays,
        locationId = selectedLocationId,
        at = today
    )
    val lowCreditMemberships = data.memberships.filter { membership ->
        val plan = data.planOf(membership)
        if (!membership.isUsable(plan, today) || plan?.type != PlanType.credits) return@filter false
        if (membership.creditsRemaining > settings.lowCreditThreshold) return@filter false
        if (selectedLocationId != null) membership.isValidFor(plan, selectedLocationId) else true
    }

    val alerts = buildList {
        val seen = mutableSetOf<String>()
        expiringMemberships.forEach { membership ->
            if (!seen.add(membership.id)) return@forEach
            val plan = data.planOf(membership)
            val member = data.member(membership.memberId)
            add(
                DashboardAlert(
                    id = membership.id,
                    memberId = member?.id,
                    title = member?.fullName ?: "Iscritto",
                    subtitle = "${membership.planName(plan)} · ${membership.expiryDescription(today)}",
                    color = AppTheme.warning,
                    icon = Icons.Default.AccessTime
                )
            )
        }
        lowCreditMemberships.forEach { membership ->
            if (!seen.add(membership.id)) return@forEach
            val plan = data.planOf(membership)
            val member = data.member(membership.memberId)
            add(
                DashboardAlert(
                    id = membership.id,
                    memberId = member?.id,
                    title = member?.fullName ?: "Iscritto",
                    subtitle = "${membership.planName(plan)} · ${membership.creditsRemaining} ingressi residui",
                    color = AppTheme.info,
                    icon = Icons.Default.ConfirmationNumber
                )
            )
        }
    }

    val sevenDayData = ReportingService.dailyRevenue(data.payments, 7, selectedLocationId, today)
    val sevenDayRevenue = sevenDayData.sumOf { it.amount }

    val todaySessions = data.sessions
        .filter { session ->
            session.startDate.isToday() && !session.isCancelled && matches(data.course(session.courseId)?.locationId)
        }
        .sortedBy { it.startDate }

    ScreenScaffold(
        title = "Dashboard",
        actions = {
            LocationPicker(
                selectedId = selectedLocationId,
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Intestazione
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    settings.displayBusinessName.uppercase(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.brand
                )
                Text("Ciao, ${settings.operatorName}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(today.longDate(), fontSize = 14.sp, color = AppTheme.secondaryText)
            }

            // Azioni rapide
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction(title = "Nuovo iscritto", icon = Icons.Default.PersonAdd, onClick = onNewMember, modifier = Modifier.weight(1f))
                QuickAction(title = "Ingresso", icon = Icons.Default.ConfirmationNumber, onClick = onSellEntry, modifier = Modifier.weight(1f))
                QuickAction(title = "Abbonamento", icon = Icons.Default.CreditCard, onClick = onSellMembership, modifier = Modifier.weight(1f))
            }

            // KPI
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Incasso oggi",
                        value = todayRevenue.euro(),
                        subtitle = "${todayPayments.size} pagamenti",
                        icon = Icons.Default.Euro,
                        tint = AppTheme.success,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenDetail(DashboardDetailKind.TodayPayments) }
                    )
                    StatCard(
                        title = "Ingressi oggi",
                        value = "${todayCheckIns.size}",
                        subtitle = "Registrati in reception",
                        icon = Icons.Default.CheckCircle,
                        tint = AppTheme.info,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenDetail(DashboardDetailKind.TodayCheckIns) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Abbonamenti attivi",
                        value = "${activeMemberships.size}",
                        subtitle = "In tutte le sedi",
                        icon = Icons.Default.Group,
                        tint = AppTheme.brand,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenDetail(DashboardDetailKind.ActiveMemberships) }
                    )
                    StatCard(
                        title = "In scadenza",
                        value = "${expiringMemberships.size}",
                        subtitle = "Entro ${settings.leadDays} giorni",
                        icon = Icons.Default.AccessTime,
                        tint = AppTheme.warning,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenDetail(DashboardDetailKind.ExpiringMemberships) }
                    )
                }
            }

            // Avvisi
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Avvisi", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (alerts.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppTheme.danger)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text("${alerts.size}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                    if (alerts.isEmpty()) {
                        Text(
                            "Nessuna scadenza o criticità nei prossimi giorni.",
                            fontSize = 14.sp,
                            color = AppTheme.secondaryText
                        )
                    } else {
                        alerts.take(5).forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (item.memberId != null) Modifier.clickable { onOpenMember(item.memberId) }
                                        else Modifier
                                    )
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(item.color.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(item.icon, contentDescription = null, tint = item.color, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.subtitle, fontSize = 12.sp, color = AppTheme.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("›", fontSize = 16.sp, color = AppTheme.secondaryText)
                            }
                        }
                    }
                }
            }

            // Andamento incassi
            AppCard(onClick = { onOpenDetail(DashboardDetailKind.SevenDayPayments) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Incassi ultimi 7 giorni", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(sevenDayRevenue.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Apri dettagli incassi",
                            tint = AppTheme.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    RevenueBarChart(data = sevenDayData)
                }
            }

            // Corsi di oggi
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Corsi di oggi", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${todaySessions.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                    }
                    if (todaySessions.isEmpty()) {
                        Text("Nessuna lezione in programma oggi.", fontSize = 14.sp, color = AppTheme.secondaryText)
                    } else {
                        todaySessions.forEach { session ->
                            val course = data.course(session.courseId)
                            val room = data.room(session.roomId)
                            val instructor = data.instructor(session.instructorId)
                            val allBookings = data.bookings
                            val full = session.isFull(course, room, allBookings)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenSession(session.id) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(46.dp)
                                ) {
                                    Text(session.startDate.shortTime(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(session.endDate.shortTime(), fontSize = 11.sp, color = AppTheme.secondaryText)
                                }
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(AppTheme.color(course?.colorHex ?: "#0E7C6B"))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(session.title(course), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${room?.name ?: "Sala"} · ${instructor?.fullName ?: "Istruttore"}",
                                        fontSize = 12.sp,
                                        color = AppTheme.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge(
                                    text = session.occupancyText(course, room, allBookings),
                                    color = if (full) AppTheme.danger else AppTheme.success
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(AppTheme.card)
            .border(1.dp, Color(0x0D0F172A), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AppTheme.brand.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = AppTheme.brand, modifier = Modifier.size(19.dp))
        }
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Elenco di dettaglio aperto da una scheda KPI della dashboard.
 * Applica gli stessi filtri della dashboard (sede selezionata, data odierna, soglia avvisi)
 * e permette di aprire la scheda dell'iscritto collegato.
 */
@Composable
fun DashboardDetailScreen(
    data: AppData,
    settings: AppSettings,
    kind: DashboardDetailKind,
    onBack: () -> Unit,
    onOpenMember: (String) -> Unit
) {
    val selectedLocationId = settings.selectedLocationId
    val today = now()

    fun matches(locationId: String?): Boolean =
        selectedLocationId == null || locationId == selectedLocationId

    val todayPayments = data.payments
        .filter { it.date.isToday() && matches(it.locationId) }
        .sortedByDescending { it.date }
    val todayCheckIns = CheckInService.checkInsToday(data.checkIns, selectedLocationId, today)
        .sortedByDescending { it.date }
    val activeMemberships = data.memberships
        .filter { membership ->
            val plan = data.planOf(membership)
            if (!membership.isUsable(plan, today)) return@filter false
            if (selectedLocationId != null) membership.isValidFor(plan, selectedLocationId) else true
        }
        .sortedBy { it.endDate ?: Long.MAX_VALUE }
    val expiringMemberships = SubscriptionService.expiring(
        memberships = data.memberships,
        plans = data.plans,
        withinDays = settings.leadDays,
        locationId = selectedLocationId,
        at = today
    )
        .distinctBy { it.id }
        .sortedBy { it.endDate ?: Long.MAX_VALUE }

    val todayDate = Instant.ofEpochMilli(today.startOfDay())
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
    val sevenDayFrom = todayDate.minusDays(6)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val sevenDayTo = todayDate.plusDays(1)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val sevenDayPayments = ReportingService.filtered(
        data.payments,
        sevenDayFrom,
        sevenDayTo,
        selectedLocationId
    ).sortedByDescending { it.date }
    val sevenDayRevenue = sevenDayPayments.sumOf { it.amount }

    val payments = when (kind) {
        DashboardDetailKind.TodayPayments -> todayPayments
        DashboardDetailKind.SevenDayPayments -> sevenDayPayments
        else -> emptyList()
    }
    val title = when (kind) {
        DashboardDetailKind.TodayPayments -> "Incasso oggi"
        DashboardDetailKind.TodayCheckIns -> "Ingressi oggi"
        DashboardDetailKind.ActiveMemberships -> "Abbonamenti attivi"
        DashboardDetailKind.ExpiringMemberships -> "In scadenza"
        DashboardDetailKind.SevenDayPayments -> "Incassi ultimi 7 giorni"
    }
    val icon = when (kind) {
        DashboardDetailKind.TodayPayments, DashboardDetailKind.SevenDayPayments -> Icons.Default.Euro
        DashboardDetailKind.TodayCheckIns -> Icons.Default.CheckCircle
        DashboardDetailKind.ActiveMemberships -> Icons.Default.Group
        DashboardDetailKind.ExpiringMemberships -> Icons.Default.AccessTime
    }
    val tint = when (kind) {
        DashboardDetailKind.TodayPayments, DashboardDetailKind.SevenDayPayments -> AppTheme.success
        DashboardDetailKind.TodayCheckIns -> AppTheme.info
        DashboardDetailKind.ActiveMemberships -> AppTheme.brand
        DashboardDetailKind.ExpiringMemberships -> AppTheme.warning
    }
    val summaryValue = when (kind) {
        DashboardDetailKind.TodayPayments -> todayPayments.sumOf { it.amount }.euro()
        DashboardDetailKind.TodayCheckIns -> "${todayCheckIns.size}"
        DashboardDetailKind.ActiveMemberships -> "${activeMemberships.size}"
        DashboardDetailKind.ExpiringMemberships -> "${expiringMemberships.size}"
        DashboardDetailKind.SevenDayPayments -> sevenDayRevenue.euro()
    }
    val summarySubtitle = when (kind) {
        DashboardDetailKind.TodayPayments -> "${todayPayments.size} pagamenti registrati oggi"
        DashboardDetailKind.TodayCheckIns -> "Registrati in reception"
        DashboardDetailKind.ActiveMemberships -> "Abbonamenti utilizzabili"
        DashboardDetailKind.ExpiringMemberships -> "Entro ${settings.leadDays} giorni"
        DashboardDetailKind.SevenDayPayments -> "${sevenDayPayments.size} pagamenti negli ultimi 7 giorni"
    }
    val emptyTitle = when (kind) {
        DashboardDetailKind.TodayPayments -> "Nessun incasso oggi"
        DashboardDetailKind.TodayCheckIns -> "Nessun ingresso oggi"
        DashboardDetailKind.ActiveMemberships -> "Nessun abbonamento attivo"
        DashboardDetailKind.ExpiringMemberships -> "Nessun abbonamento in scadenza"
        DashboardDetailKind.SevenDayPayments -> "Nessun incasso negli ultimi 7 giorni"
    }
    val emptyMessage = when (kind) {
        DashboardDetailKind.TodayPayments -> "I pagamenti registrati oggi compariranno qui."
        DashboardDetailKind.TodayCheckIns -> "Gli ingressi registrati in reception compariranno qui con orario, tipo, sede e operatore."
        DashboardDetailKind.ActiveMemberships -> "Gli abbonamenti attivi compariranno qui con iscritto, piano e scadenza."
        DashboardDetailKind.ExpiringMemberships -> "Nessun abbonamento scade entro ${settings.leadDays} giorni."
        DashboardDetailKind.SevenDayPayments -> "I pagamenti degli ultimi 7 giorni compariranno qui."
    }
    val scopeText = data.location(selectedLocationId)?.name ?: "Tutte le sedi"

    ScreenScaffold(title = title, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(summaryValue, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(summarySubtitle, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tint)
                        Text("Sede: $scopeText", fontSize = 12.sp, color = AppTheme.secondaryText)
                    }
                }
            }

            when (kind) {
                DashboardDetailKind.TodayPayments, DashboardDetailKind.SevenDayPayments -> {
                    if (payments.isEmpty()) {
                        item {
                            AppCard {
                                EmptyState(icon = icon, title = emptyTitle, message = emptyMessage)
                            }
                        }
                    } else {
                        items(payments, key = { it.id }) { payment ->
                            PaymentDetailRow(payment = payment, data = data, onOpenMember = onOpenMember)
                        }
                    }
                }

                DashboardDetailKind.TodayCheckIns -> {
                    if (todayCheckIns.isEmpty()) {
                        item {
                            AppCard {
                                EmptyState(icon = icon, title = emptyTitle, message = emptyMessage)
                            }
                        }
                    } else {
                        items(todayCheckIns, key = { it.id }) { checkIn ->
                            CheckInDetailRow(checkIn = checkIn, data = data, onOpenMember = onOpenMember)
                        }
                    }
                }

                DashboardDetailKind.ActiveMemberships -> {
                    if (activeMemberships.isEmpty()) {
                        item {
                            AppCard {
                                EmptyState(icon = icon, title = emptyTitle, message = emptyMessage)
                            }
                        }
                    } else {
                        items(activeMemberships, key = { it.id }) { membership ->
                            MembershipDetailRow(
                                membership = membership,
                                data = data,
                                today = today,
                                selectedLocationId = selectedLocationId,
                                onOpenMember = onOpenMember
                            )
                        }
                    }
                }

                DashboardDetailKind.ExpiringMemberships -> {
                    if (expiringMemberships.isEmpty()) {
                        item {
                            AppCard {
                                EmptyState(icon = icon, title = emptyTitle, message = emptyMessage)
                            }
                        }
                    } else {
                        items(expiringMemberships, key = { it.id }) { membership ->
                            MembershipDetailRow(
                                membership = membership,
                                data = data,
                                today = today,
                                selectedLocationId = selectedLocationId,
                                onOpenMember = onOpenMember
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentDetailRow(
    payment: PaymentEntity,
    data: AppData,
    onOpenMember: (String) -> Unit
) {
    val member: MemberEntity? = data.member(payment.memberId)
    val displayName = member?.fullName ?: payment.note.ifBlank { "Ospite" }
    val color = payment.method.tint
    val openMember: (() -> Unit)? = if (member != null) {
        { onOpenMember(member.id) }
    } else {
        null
    }

    AppCard(padding = 12.dp, onClick = openMember) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CreditCard, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${payment.kindDescription} · ${payment.method.title}",
                    fontSize = 12.sp,
                    color = AppTheme.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append("${payment.date.shortDate()} ${payment.date.shortTime()} · ${data.locationName(payment.locationId)}")
                        if (payment.receiptNumber.isNotBlank()) append(" · Ricevuta ${payment.receiptNumber}")
                    },
                    fontSize = 11.sp,
                    color = AppTheme.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(payment.amount.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (member != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Apri iscritto",
                    tint = AppTheme.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CheckInDetailRow(
    checkIn: CheckInEntity,
    data: AppData,
    onOpenMember: (String) -> Unit
) {
    val member = data.member(checkIn.memberId)
    val displayName = checkIn.displayName(member)
    val color = checkIn.kind.tint
    val details = buildList {
        add("${checkIn.date.shortTime()} · ${checkIn.kind.title}")
        if (checkIn.operatorName.isNotBlank()) add("Operatore ${checkIn.operatorName}")
        add(data.locationName(checkIn.locationId))
    }.joinToString(" · ")
    val openMember: (() -> Unit)? = if (member != null) {
        { onOpenMember(member.id) }
    } else {
        null
    }

    AppCard(padding = 12.dp, onClick = openMember) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(details, fontSize = 12.sp, color = AppTheme.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (checkIn.note.isNotBlank() && member != null) {
                    Text(checkIn.note, fontSize = 11.sp, color = AppTheme.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (checkIn.amountPaid > 0) {
                Spacer(Modifier.width(8.dp))
                Text(checkIn.amountPaid.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (member != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Apri iscritto",
                    tint = AppTheme.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MembershipDetailRow(
    membership: MembershipEntity,
    data: AppData,
    today: Long,
    selectedLocationId: String?,
    onOpenMember: (String) -> Unit
) {
    val member = data.member(membership.memberId)
    val plan = data.planOf(membership)
    val membershipStatus = membership.status(plan, today)
    val locationLabel = when {
        selectedLocationId != null -> data.locationName(selectedLocationId)
        plan == null || plan.allowedLocationIDs.isEmpty() -> "Tutte le sedi"
        else -> plan.allowedLocationIDs.joinToString(", ") { data.locationName(it) }
    }
    val openMember: (() -> Unit)? = if (member != null) {
        { onOpenMember(member.id) }
    } else {
        null
    }

    AppCard(padding = 12.dp, onClick = openMember) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(initials = member?.initials ?: "?", size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(member?.fullName ?: "Iscritto", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${membership.planName(plan)} · ${membership.creditsDescription(plan)}",
                    fontSize = 12.sp,
                    color = AppTheme.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${membership.expiryDescription(today)} · $locationLabel",
                    fontSize = 11.sp,
                    color = AppTheme.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            StatusBadge(text = membershipStatus.title, color = membershipStatus.tint)
            if (member != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Apri iscritto",
                    tint = AppTheme.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

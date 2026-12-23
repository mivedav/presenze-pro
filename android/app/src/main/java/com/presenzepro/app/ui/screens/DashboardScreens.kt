@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppData
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.creditsDescription
import com.presenzepro.app.domain.effectiveCapacity
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.isFull
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import com.presenzepro.app.domain.occupancyText
import com.presenzepro.app.domain.planName
import com.presenzepro.app.domain.title
import com.presenzepro.app.domain.confirmedBookings
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.ReportingService
import com.presenzepro.app.services.SubscriptionService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.LocationPicker
import com.presenzepro.app.ui.components.RevenueBarChart
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.StatCard
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.theme.AppTheme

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
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Ingressi oggi",
                        value = "${todayCheckIns.size}",
                        subtitle = "Registrati in reception",
                        icon = Icons.Default.CheckCircle,
                        tint = AppTheme.info,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Abbonamenti attivi",
                        value = "${activeMemberships.size}",
                        subtitle = "In tutte le sedi",
                        icon = Icons.Default.Group,
                        tint = AppTheme.brand,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "In scadenza",
                        value = "${expiringMemberships.size}",
                        subtitle = "Entro ${settings.leadDays} giorni",
                        icon = Icons.Default.AccessTime,
                        tint = AppTheme.warning,
                        modifier = Modifier.weight(1f)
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
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Incassi ultimi 7 giorni", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(sevenDayRevenue.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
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

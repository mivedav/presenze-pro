package com.presenzepro.pc.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.pc.core.CheckInOps
import com.presenzepro.pc.core.DAY_MILLIS
import com.presenzepro.pc.core.PaymentMethod
import com.presenzepro.pc.core.Reporting
import com.presenzepro.pc.core.SubscriptionOps
import com.presenzepro.pc.core.confirmedBookings
import com.presenzepro.pc.core.effectiveCapacity
import com.presenzepro.pc.core.euro
import com.presenzepro.pc.core.expiryDescription
import com.presenzepro.pc.core.isUsable
import com.presenzepro.pc.core.isValidFor
import com.presenzepro.pc.core.now
import com.presenzepro.pc.core.shortTime
import com.presenzepro.pc.core.startOfDay
import com.presenzepro.pc.core.weekdayShort

@Composable
fun DashboardScreen(controller: AppController, onNavigate: (String) -> Unit) {
    val data = controller.data
    val locationId = data.settings.selectedLocationId
    val at = now()
    val todayStart = at.startOfDay()
    val todayEnd = todayStart + DAY_MILLIS
    val todayRevenue = Reporting.total(data.payments, todayStart, todayEnd, locationId)
    val todayCheckIns = Reporting.entryCount(data.checkIns, todayStart, todayEnd, locationId)
    val activeMemberships = data.memberships.count { m ->
        val plan = data.plan(m.planId)
        m.isUsable(plan, at) && (locationId == null || m.isValidFor(plan, locationId))
    }
    val expiring = SubscriptionOps.expiring(data, data.settings.leadDays, locationId, at)
    val lowCredit = data.memberships.filter { m ->
        val plan = data.plan(m.planId)
        plan?.type == com.presenzepro.pc.core.PlanType.credits &&
            m.isUsable(plan, at) && m.creditsRemaining <= data.settings.lowCreditThreshold &&
            (locationId == null || m.isValidFor(plan, locationId))
    }
    val todaySessions = data.sessions.filter { s ->
        !s.isCancelled && s.startDate in todayStart until todayEnd &&
            (locationId == null || data.course(s.courseId)?.locationId == locationId)
    }.sortedBy { it.startDate }
    val daily = Reporting.dailyRevenue(data.payments, 7, locationId, at)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle(
            "Dashboard",
            "Panoramica di ${data.settings.businessName.ifBlank { "Presenze Pro" }}"
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            KpiCard("Incasso di oggi", todayRevenue.euro(), "Pagamenti registrati oggi", Palette.Primary, Modifier.weight(1f))
            KpiCard("Ingressi di oggi", todayCheckIns.toString(), "Check-in e ingressi singoli", Palette.Blue, Modifier.weight(1f))
            KpiCard("Abbonamenti attivi", activeMemberships.toString(), "Utilizzabili in questa sede", Palette.PrimaryDark, Modifier.weight(1f))
            KpiCard("In scadenza", expiring.size.toString(), "Entro ${data.settings.leadDays} giorni", Palette.Warning, Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PanelCard(modifier = Modifier.weight(1.15f)) {
                Column {
                    SectionTitle("Avvisi")
                    if (expiring.isEmpty() && lowCredit.isEmpty()) {
                        EmptyState("Nessun avviso: tutti gli abbonamenti sono in regola.")
                    } else {
                        expiring.take(5).forEach { m ->
                            val member = data.member(m.memberId)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                    .clickable { onNavigate("Iscritti") },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Badge("In scadenza", Palette.Warning, Palette.WarningSoft)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member?.fullName ?: "Iscritto", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${data.plan(m.planId)?.name ?: "Abbonamento"} • ${m.expiryDescription(at)}",
                                        fontSize = 11.sp, color = Palette.TextSecondary
                                    )
                                }
                            }
                        }
                        lowCredit.take(5).forEach { m ->
                            val member = data.member(m.memberId)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                    .clickable { onNavigate("Iscritti") },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Badge("Crediti bassi", Palette.Danger, Palette.DangerSoft)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member?.fullName ?: "Iscritto", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${data.plan(m.planId)?.name ?: "Abbonamento"} • ${m.creditsRemaining} ingressi residui",
                                        fontSize = 11.sp, color = Palette.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            PanelCard(modifier = Modifier.weight(1f)) {
                Column {
                    SectionTitle("Lezioni di oggi")
                    if (todaySessions.isEmpty()) {
                        EmptyState("Nessuna lezione in programma oggi.")
                    } else {
                        todaySessions.forEach { session ->
                            val course = data.course(session.courseId)
                            val room = data.room(session.roomId)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.width(62.dp)) {
                                    Text(session.startDate.shortTime(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
                                    Text(session.timeRange.substringAfter("-"), fontSize = 10.sp, color = Palette.TextSecondary)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(course?.name ?: "Corso", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${room?.name ?: "Sala"} • ${session.confirmedBookings(data.bookings).size}/${session.effectiveCapacity(course, room)}",
                                        fontSize = 11.sp, color = Palette.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PanelCard(modifier = Modifier.weight(1.4f)) {
                Column {
                    SectionTitle("Incassi ultimi 7 giorni")
                    val max = maxOf(1.0, daily.maxOfOrNull { it.amount } ?: 1.0)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(150.dp).padding(top = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        daily.forEach { day ->
                            Column(
                                modifier = Modifier.weight(1f).fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(day.amount.euro(), fontSize = 9.sp, color = Palette.TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(((day.amount / max) * 86).dp.coerceAtLeast(3.dp))
                                        .background(
                                            if (day.amount > 0) Palette.Primary else Palette.Border,
                                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                        )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(day.date.weekdayShort(), fontSize = 10.sp, color = Palette.TextSecondary)
                            }
                        }
                    }
                }
            }
            PanelCard(modifier = Modifier.weight(1f)) {
                Column {
                    SectionTitle("Accessi rapidi")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryButton("Check-in", { onNavigate("Check-in") }, modifier = Modifier.weight(1f))
                        SecondaryButton("Iscritti", { onNavigate("Iscritti") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryButton("Abbonamenti", { onNavigate("Abbonamenti") }, modifier = Modifier.weight(1f))
                        SecondaryButton("Corsi", { onNavigate("Corsi e calendario") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Operatore: ${data.settings.operatorName}",
                        fontSize = 12.sp, color = Palette.TextSecondary
                    )
                    Text(
                        "Sede selezionata: ${data.location(locationId)?.name ?: "Tutte le sedi"}",
                        fontSize = 12.sp, color = Palette.TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Ultimi 7 giorni: ${daily.sumOf { it.amount }.euro()}",
                        fontSize = 12.sp, color = Palette.TextPrimary, fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.app.ShareManager
import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.toEpochMillis
import com.presenzepro.app.core.toLocalDate
import com.presenzepro.app.data.AppData
import com.presenzepro.app.domain.ToastStyle
import com.presenzepro.app.services.MethodTotal
import com.presenzepro.app.services.PdfService
import com.presenzepro.app.services.ReceiptService
import com.presenzepro.app.services.ReportingService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.ChipFilter
import com.presenzepro.app.ui.components.DatePickerField
import com.presenzepro.app.ui.components.LocationPicker
import com.presenzepro.app.ui.components.MessageDialog
import com.presenzepro.app.ui.components.RevenueBarChart
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.StatCard
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint
import java.time.LocalDate

private enum class ReportPeriod(val title: String) {
    today("Oggi"),
    week("7 giorni"),
    month("Mese"),
    year("Anno"),
    custom("Personalizzato")
}

@Composable
fun ReportsScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(ReportPeriod.month) }
    val today = now()
    var customFrom by remember { mutableLongStateOf(today.toLocalDate().minusDays(30).toEpochMillis()) }
    var customTo by remember { mutableLongStateOf(today.startOfDay()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val todayDate: LocalDate = today.toLocalDate()
    val endExclusive: Long = todayDate.plusDays(1).toEpochMillis()
    val range: Pair<Long, Long> = when (period) {
        ReportPeriod.today -> todayDate.toEpochMillis() to endExclusive
        ReportPeriod.week -> todayDate.minusDays(6).toEpochMillis() to endExclusive
        ReportPeriod.month -> todayDate.withDayOfMonth(1).toEpochMillis() to endExclusive
        ReportPeriod.year -> todayDate.withDayOfYear(1).toEpochMillis() to endExclusive
        ReportPeriod.custom -> {
            val start = customFrom.startOfDay()
            val end = customTo.toLocalDate().plusDays(1).toEpochMillis()
            start to maxOf(start, end)
        }
    }
    val from = range.first
    val to = range.second
    val lastDay = (to - DAY_MILLIS).startOfDay()
    val locationFilter = settings.selectedLocationId

    val rangePayments = ReportingService.filtered(data.payments, from, to, locationFilter)
    val totalRevenue = rangePayments.sumOf { it.amount }
    val totalEntries = ReportingService.entryCount(data.checkIns, from, to, locationFilter)
    val averageTicket = ReportingService.averageTicket(data.payments, from, to, locationFilter)
    val newMembersCount = data.members.count { it.createdAt >= from && it.createdAt < to }
    val membershipsSold = rangePayments.count { it.kind == "membership" }
    val singleEntriesSold = rangePayments.count { it.kind == "singleEntry" }
    val methodTotals = ReportingService.methodTotals(data.payments, from, to, locationFilter)
    val locationTotals = ReportingService.locationTotals(
        payments = data.payments,
        locations = data.locations.filter { location ->
            if (locationFilter == null) true else location.id == locationFilter
        },
        from = from,
        to = to
    )
    val occupancyRows = run {
        val filteredSessions = data.sessions.filter { session ->
            if (locationFilter == null) true else data.course(session.courseId)?.locationId == locationFilter
        }
        ReportingService.occupancy(filteredSessions, data.bookings, data.courses, data.rooms, from, to)
    }
    val weeklyData = ReportingService.dailyRevenue(data.payments, 7, locationFilter, today)
    val averageOccupancyPercent = if (occupancyRows.isEmpty()) 0
    else ((occupancyRows.sumOf { it.rate } / occupancyRows.size) * 100).toInt()

    ScreenScaffold(
        title = "Report e incassi",
        onBack = onBack,
        actions = {
            LocationPicker(
                selectedId = locationFilter,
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
            // Selettore periodo
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { item ->
                        ChipFilter(title = item.title, selected = period == item, onClick = { period = item })
                    }
                }
                if (period == ReportPeriod.custom) {
                    AppCard(padding = 12.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DatePickerField(
                                label = "Da",
                                millis = customFrom,
                                onChange = { customFrom = it },
                                modifier = Modifier.weight(1f)
                            )
                            DatePickerField(
                                label = "A",
                                millis = customTo,
                                onChange = { customTo = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Text(
                    "Periodo: ${from.shortDate()} – ${lastDay.shortDate()}",
                    fontSize = 12.sp,
                    color = AppTheme.secondaryText
                )
            }

            // KPI
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Incasso totale",
                        value = totalRevenue.euro(),
                        subtitle = "${rangePayments.size} pagamenti",
                        icon = Icons.Default.Euro,
                        tint = AppTheme.success,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Ingressi",
                        value = "$totalEntries",
                        subtitle = "Registrati nel periodo",
                        icon = Icons.Default.CheckCircle,
                        tint = AppTheme.info,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Abbonamenti venduti",
                        value = "$membershipsSold",
                        subtitle = "$singleEntriesSold ingressi singoli",
                        icon = Icons.Default.CreditCard,
                        tint = AppTheme.brand,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Ticket medio",
                        value = averageTicket.euro(),
                        subtitle = "$newMembersCount nuovi iscritti",
                        icon = Icons.Default.ShowChart,
                        tint = AppTheme.warning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Andamento ultimi 7 giorni
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Andamento ultimi 7 giorni", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(weeklyData.sumOf { it.amount }.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                    }
                    RevenueBarChart(data = weeklyData)
                }
            }

            // Incassi per metodo
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Incassi per metodo", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (methodTotals.isEmpty()) {
                        Text("Nessun incasso nel periodo selezionato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                    } else {
                        val maxAmount = maxOf(methodTotals.maxOfOrNull { it.amount } ?: 0.0, 1.0)
                        methodTotals.forEach { item ->
                            MethodBar(item = item, maxAmount = maxAmount)
                        }
                    }
                }
            }

            // Incassi per sede
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Incassi per sede", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (locationTotals.isEmpty()) {
                        Text("Nessun incasso nel periodo selezionato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                    } else {
                        val maxAmount = maxOf(locationTotals.maxOfOrNull { it.amount } ?: 0.0, 1.0)
                        locationTotals.forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(6.dp))
                                    Text("· ${item.count} pagamenti", fontSize = 12.sp, color = AppTheme.secondaryText, modifier = Modifier.weight(1f))
                                    Text(item.amount.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                ProgressBar(fraction = (item.amount / maxAmount).toFloat(), color = AppTheme.brand)
                            }
                        }
                    }
                }
            }

            // Occupazione corsi
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Occupazione corsi", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (occupancyRows.isNotEmpty()) {
                            Text("Media $averageOccupancyPercent%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.brand)
                        }
                    }
                    if (occupancyRows.isEmpty()) {
                        Text("Nessuna lezione nel periodo selezionato.", fontSize = 14.sp, color = AppTheme.secondaryText)
                    } else {
                        occupancyRows.take(10).forEach { row ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(row.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${row.booked}/${row.capacity} prenotati", fontSize = 12.sp, color = AppTheme.secondaryText)
                                }
                                StatusBadge(
                                    text = "${(row.rate * 100).toInt()}%",
                                    color = when {
                                        row.rate >= 0.85 -> AppTheme.danger
                                        row.rate >= 0.5 -> AppTheme.success
                                        else -> AppTheme.warning
                                    }
                                )
                            }
                        }
                        if (occupancyRows.size > 10) {
                            Text("Mostrate le prime 10 lezioni del periodo.", fontSize = 11.sp, color = AppTheme.secondaryText)
                        }
                    }
                }
            }

            // Esporta
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Esporta", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Esporta i movimenti del periodo selezionato per il commercialista o salva un report riepilogativo.",
                        fontSize = 13.sp,
                        color = AppTheme.secondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(
                            text = "CSV incassi",
                            icon = Icons.Default.TableChart,
                            onClick = {
                                vm.launch(
                                    block = {
                                        val csv = ReceiptService.paymentsCSV(rangePayments, data.members, data.locations)
                                        val name = "incassi-${from.shortDate().replace("/", "-")}.csv"
                                        val uri = ShareManager.writeSharedFile(context, name, csv.toByteArray(Charsets.UTF_8))
                                        ShareManager.shareFile(context, uri, "text/csv", "Esporta CSV incassi")
                                    },
                                    onError = { errorMessage = "Impossibile creare il file CSV: $it" }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(
                            text = "Report PDF",
                            icon = Icons.Default.Description,
                            onClick = {
                                vm.launch(
                                    block = {
                                        val pdf = PdfService.reportPDF(
                                            businessName = settings.displayBusinessName,
                                            from = from,
                                            to = lastDay,
                                            total = totalRevenue,
                                            entries = totalEntries,
                                            average = averageTicket,
                                            methodTotals = methodTotals,
                                            locationTotals = locationTotals
                                        )
                                        val name = ReceiptService.safeFileName("report-incassi", "pdf")
                                        val uri = ShareManager.writeSharedFile(context, name, pdf)
                                        ShareManager.shareFile(context, uri, "application/pdf", "Condividi report PDF")
                                        vm.toast.show("Report PDF pronto per la condivisione")
                                    },
                                    onError = { errorMessage = "Impossibile creare il report PDF: $it" }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    errorMessage?.let { message ->
        MessageDialog(title = "Esportazione non riuscita", message = message, onDismiss = { errorMessage = null })
    }
}

@Composable
private fun MethodBar(item: MethodTotal, maxAmount: Double) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = when (item.method) {
                    com.presenzepro.app.domain.PaymentMethod.cash -> Icons.Default.Payments
                    com.presenzepro.app.domain.PaymentMethod.card -> Icons.Default.CreditCard
                    com.presenzepro.app.domain.PaymentMethod.bankTransfer -> Icons.Default.ShowChart
                    com.presenzepro.app.domain.PaymentMethod.other -> Icons.Default.ConfirmationNumber
                },
                contentDescription = null,
                tint = item.method.tint,
                modifier = Modifier.size(20.dp)
            )
            Text(item.method.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("· ${item.count}", fontSize = 12.sp, color = AppTheme.secondaryText, modifier = Modifier.weight(1f))
            Text(item.amount.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        ProgressBar(fraction = (item.amount / maxAmount).toFloat(), color = item.method.tint)
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x0F0F172A))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color)
        )
    }
}

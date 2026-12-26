package com.presenzepro.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import java.util.Locale

@Composable
fun ReportsScreen(controller: AppController) {
    val data = controller.data
    var fromText by remember { mutableStateOf(Reporting.rangePreset("Mese").first.shortDate()) }
    var toText by remember { mutableStateOf((Reporting.rangePreset("Mese").second - DAY_MILLIS).shortDate()) }
    var activePreset by remember { mutableStateOf("Mese") }
    var locationId by remember { mutableStateOf<String?>(data.settings.selectedLocationId) }
    var courseGroup by remember { mutableStateOf("sede") }

    val from = parseItalianDate(fromText) ?: now().startOfDay()
    val toExclusive = (parseItalianDate(toText) ?: now().startOfDay()).let { it + DAY_MILLIS }
    val validRange = toExclusive > from

    fun applyPreset(preset: String) {
        val (start, end) = Reporting.rangePreset(preset)
        fromText = start.shortDate()
        toText = (end - DAY_MILLIS).shortDate()
        activePreset = preset
    }

    val payments = Reporting.filtered(data.payments, from, toExclusive, locationId)
    val total = payments.sumOf { it.amount }
    val entries = Reporting.entryCount(data.checkIns, from, toExclusive, locationId)
    val newMembers = data.members.count { it.createdAt >= from && it.createdAt < toExclusive }
    val methodTotals = Reporting.methodTotals(data.payments, from, toExclusive, locationId)
    val locationTotals = Reporting.locationTotals(data, from, toExclusive)
    val occupancy = Reporting.occupancy(data, from, toExclusive)
    val dailyRows = buildList {
        var day = from.startOfDay()
        var guard = 0
        while (day < toExclusive && guard < 120) {
            val next = day + DAY_MILLIS
            add(day to Reporting.filtered(data.payments, day, next, locationId).sumOf { it.amount })
            day = next
            guard++
        }
    }
    val maxDaily = maxOf(1.0, dailyRows.maxOfOrNull { it.second } ?: 1.0)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle(
            "Report e statistiche",
            "Analisi incassi, ingressi e occupazione • ${from.shortDate()} – ${(toExclusive - DAY_MILLIS).shortDate()}"
        )

        PanelCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), padding = 12) {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("Oggi", "7 giorni", "Mese", "Anno", "30 giorni").forEach { preset ->
                        FilterChip(preset, activePreset == preset) { applyPreset(preset) }
                    }
                    Spacer(Modifier.width(8.dp))
                    FormField("Dal (gg/mm/aaaa)", fromText, { fromText = it; activePreset = "" }, Modifier.width(150.dp))
                    FormField("Al (gg/mm/aaaa)", toText, { toText = it; activePreset = "" }, Modifier.width(150.dp))
                    IdDropdown(
                        "Sede",
                        locationId,
                        listOf<Pair<String?, String>>(null to "Tutte le sedi") + data.locations.map { it.id to it.name },
                        { locationId = it },
                        Modifier.width(210.dp)
                    )
                }
                if (!validRange) {
                    Spacer(Modifier.height(6.dp))
                    Text("Intervallo date non valido: la data finale deve essere successiva alla data iniziale.", fontSize = 12.sp, color = Palette.Danger)
                }
            }
        }

        if (validRange) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Incasso totale", total.euro(), "${payments.size} pagamenti", Palette.Primary, Modifier.weight(1f))
                KpiCard("Ingressi", entries.toString(), "Check-in e ingressi singoli", Palette.Blue, Modifier.weight(1f))
                KpiCard("Ticket medio", Reporting.averageTicket(data.payments, from, toExclusive, locationId).euro(), "Per pagamento", Palette.PrimaryDark, Modifier.weight(1f))
                KpiCard("Nuovi iscritti", newMembers.toString(), "Creati nel periodo", Palette.Purple, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                PanelCard(modifier = Modifier.weight(1.3f), padding = 16) {
                    Column {
                        SectionTitle("Andamento incassi")
                        if (dailyRows.isEmpty()) {
                            EmptyState("Nessun dato nel periodo.")
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 10.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                dailyRows.forEach { (day, amount) ->
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        if (dailyRows.size <= 16) {
                                            Text(if (amount > 0) amount.euro() else "", fontSize = 8.sp, color = Palette.TextSecondary, maxLines = 1)
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.7f)
                                                .height(((amount / maxDaily) * 100).dp.coerceAtLeast(2.dp))
                                                .background(if (amount > 0) Palette.Primary else Palette.Border, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        if (dailyRows.size <= 16) {
                                            Text(day.shortDate().take(5), fontSize = 9.sp, color = Palette.TextSecondary, maxLines = 1)
                                        }
                                    }
                                }
                            }
                            if (dailyRows.size > 16) {
                                Text("${dailyRows.size} giorni nel periodo • massimo giornaliero ${maxDaily.euro()}", fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                        }
                    }
                }
                PanelCard(modifier = Modifier.weight(1f), padding = 16) {
                    Column {
                        SectionTitle("Incassi per metodo")
                        if (methodTotals.isEmpty()) Text("Nessun pagamento nel periodo.", fontSize = 12.sp, color = Palette.TextSecondary)
                        methodTotals.forEach { m ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(m.method.title, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("${m.count} pag.", fontSize = 11.sp, color = Palette.TextSecondary, modifier = Modifier.padding(end = 12.dp))
                                Text(m.amount.euro(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (locationId == null && locationTotals.isNotEmpty()) {
                            SectionTitle("Incassi per sede")
                            locationTotals.forEach { loc ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(loc.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    Text("${loc.count} pag.", fontSize = 11.sp, color = Palette.TextSecondary, modifier = Modifier.padding(end = 12.dp))
                                    Text(loc.amount.euro(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                PanelCard(modifier = Modifier.weight(1.3f), padding = 16) {
                    Column {
                        SectionTitle("Occupazione lezioni (${occupancy.size})")
                        if (occupancy.isEmpty()) {
                            Text("Nessuna lezione nel periodo.", fontSize = 12.sp, color = Palette.TextSecondary)
                        } else {
                            TableHeaderRow(listOf("Lezione" to 2.4f, "Prenotati" to 1f, "Capienza" to 1f, "Occupazione" to 1f))
                            occupancy.take(25).forEach { row ->
                                TableRow(listOf(
                                    row.name to 2.4f,
                                    row.booked.toString() to 1f,
                                    row.capacity.toString() to 1f,
                                    String.format(Locale.ITALY, "%.0f%%", row.rate * 100) to 1f
                                ))
                            }
                            if (occupancy.size > 25) {
                                Text("Mostrate le prime 25 lezioni su ${occupancy.size}.", fontSize = 11.sp, color = Palette.TextSecondary)
                            }
                        }
                    }
                }
                PanelCard(modifier = Modifier.weight(1f), padding = 16) {
                    Column {
                        SectionTitle("Esporta dati")
                        Text("Esporta il report nel formato desiderato. I file vengono salvati nella cartella scelta.", fontSize = 12.sp, color = Palette.TextSecondary)
                        Spacer(Modifier.height(10.dp))
                        val rangeTag = "${from.shortDate().replace("/", "")}-${(toExclusive - DAY_MILLIS).shortDate().replace("/", "")}"
                        PrimaryButton("Report PDF", {
                            controller.saveExport(
                                "report-incassi-$rangeTag.pdf", ".pdf", "Esportazione report",
                                "Report incassi PDF $rangeTag"
                            ) { d -> ReportExport.reportPdf(d, from, toExclusive, locationId) }
                        }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton("Pagamenti CSV", {
                            controller.saveExport(
                                "pagamenti-$rangeTag.csv", ".csv", "Esportazione CSV",
                                "Pagamenti CSV $rangeTag"
                            ) { d -> CsvExporter.payments(d, Reporting.filtered(d.payments, from, toExclusive, locationId)) }
                        }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton("Excel iscritti e abbonamenti", {
                            controller.saveExport(
                                "iscritti-abbonamenti-$rangeTag.xlsx", ".xlsx", "Esportazione Excel",
                                "Excel iscritti, abbonamenti, accessi e pagamenti"
                            ) { d -> ExcelExports.members(d) }
                        }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IdDropdown(
                                "Raggruppa corsi per",
                                courseGroup,
                                listOf("sede" to "Sede", "disciplina" to "Disciplina", "instructor" to "Istruttore"),
                                { courseGroup = it ?: "sede" },
                                Modifier.weight(1f)
                            )
                            SecondaryButton("Excel corsi", {
                                controller.saveExport(
                                    "corsi-$courseGroup.xlsx", ".xlsx", "Esportazione Excel",
                                    "Excel corsi raggruppati per ${if (courseGroup == "instructor") "istruttore" else courseGroup}"
                                ) { d -> ExcelExports.courses(d, courseGroup) }
                            }, modifier = Modifier.padding(top = 16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

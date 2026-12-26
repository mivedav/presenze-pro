package com.presenzepro.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.presenzepro.pc.core.ImportInspection
import com.presenzepro.pc.ui.*
import java.nio.file.Files

enum class NavDestination(val label: String) {
    DASHBOARD("Dashboard"),
    MEMBERS("Iscritti"),
    SUBSCRIPTIONS("Abbonamenti"),
    CHECKIN("Check-in"),
    COURSES("Corsi e calendario"),
    INSTRUCTORS("Istruttori"),
    REPORTS("Report"),
    SETTINGS("Impostazioni")
}

fun main() = application {
    val windowState = rememberWindowState(width = 1440.dp, height = 920.dp)
    Window(
        onCloseRequest = ::exitApplication,
        title = "Presenze Pro 1.0.4",
        state = windowState
    ) {
        PresenzeTheme {
            val controller = remember { AppController() }
            var onboarded by remember {
                mutableStateOf(
                    Files.exists(controller.store.configFile) ||
                        controller.data.locations.isNotEmpty() || controller.data.members.isNotEmpty()
                )
            }
            if (!onboarded) {
                WelcomeScreen(controller, onDone = { onboarded = true })
            } else {
                AppShell(controller)
            }
        }
    }
}

@Composable
private fun AppShell(controller: AppController) {
    var current by remember { mutableStateOf(NavDestination.DASHBOARD) }
    Row(modifier = Modifier.fillMaxSize().background(Palette.Background)) {
        // Barra laterale
        Column(
            modifier = Modifier.width(220.dp).fillMaxHeight().background(Palette.Surface).padding(14.dp)
        ) {
            Text("Presenze Pro", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
            Text("Gestione presenze e abbonamenti", fontSize = 10.sp, color = Palette.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text("Versione 1.0.4 • PC", fontSize = 10.sp, color = Palette.TextSecondary)
            Spacer(Modifier.height(18.dp))
            NavDestination.entries.forEach { destination ->
                val selected = current == destination
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .background(if (selected) Palette.PrimarySoft else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { current = destination }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(4.dp).height(18.dp)
                            .background(if (selected) Palette.Primary else Color.Transparent, RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        destination.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) Palette.PrimaryDark else Palette.TextPrimary
                    )
                }
                Spacer(Modifier.height(2.dp))
            }
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier.fillMaxWidth().background(Palette.Background, RoundedCornerShape(8.dp)).padding(10.dp)
            ) {
                Text(
                    controller.data.settings.businessName.ifBlank { "Attività senza nome" },
                    fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Palette.TextPrimary
                )
                Text("Operatore: ${controller.data.settings.operatorName}", fontSize = 10.sp, color = Palette.TextSecondary)
                Text(
                    "Sede: ${controller.data.location(controller.data.settings.selectedLocationId)?.name ?: "Tutte le sedi"}",
                    fontSize = 10.sp, color = Palette.TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text("Offline • ${controller.store.directory}", fontSize = 8.5.sp, color = Palette.TextSecondary)
            }
        }
        // Contenuto
        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(18.dp)) {
            controller.notice?.let { notice ->
                StatusBanner(notice.text, notice.isError) { controller.dismissNotice() }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                when (current) {
                    NavDestination.DASHBOARD -> DashboardScreen(controller) { label ->
                        NavDestination.entries.firstOrNull { it.label == label }?.let { current = it }
                    }
                    NavDestination.MEMBERS -> MembersScreen(controller)
                    NavDestination.SUBSCRIPTIONS -> SubscriptionsScreen(controller)
                    NavDestination.CHECKIN -> CheckInScreen(controller)
                    NavDestination.COURSES -> CoursesScreen(controller)
                    NavDestination.INSTRUCTORS -> InstructorsScreen(controller)
                    NavDestination.REPORTS -> ReportsScreen(controller)
                    NavDestination.SETTINGS -> SettingsScreen(controller)
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(controller: AppController, onDone: () -> Unit) {
    var pendingInspection by remember { mutableStateOf<ImportInspection?>(null) }
    Box(modifier = Modifier.fillMaxSize().background(Palette.Background), contentAlignment = Alignment.Center) {
        PanelCard(modifier = Modifier.width(620.dp), padding = 28) {
            Column {
                Text("Presenze Pro", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
                Text("Versione 1.0.4 • Applicazione desktop Windows offline", fontSize = 13.sp, color = Palette.TextSecondary)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Sincronizza la configurazione con il telefono tramite un file JSON locale: nessun account, nessun server, nessuna connessione a Internet.",
                    fontSize = 13.sp, color = Palette.TextPrimary
                )
                Spacer(Modifier.height(18.dp))
                PrimaryButton("Importa configurazione dal telefono", {
                    val path = FileDialogs.open(null, "Scegli il file di configurazione JSON", ".json") ?: return@PrimaryButton
                    try {
                        val text = Files.readString(path)
                        controller.inspectImport(text)?.let { pendingInspection = it }
                    } catch (e: Exception) {
                        controller.showError("Impossibile leggere il file: ${e.message}")
                    }
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Carica dati dimostrativi", {
                    controller.loadDemo()
                    onDone()
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Inizia da zero", {
                    controller.initializeEmpty()
                    onDone()
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                controller.notice?.let { notice ->
                    StatusBanner(notice.text, notice.isError) { controller.dismissNotice() }
                }
                Text(
                    "L'archivio locale viene salvato in ${controller.store.configFile}. Prima di ogni importazione viene creato automaticamente un backup.",
                    fontSize = 11.sp, color = Palette.TextSecondary
                )
            }
        }
    }
    pendingInspection?.let { inspection ->
        ImportInspectionDialog(
            inspection = inspection,
            onDismiss = { pendingInspection = null },
            onConfirm = {
                pendingInspection = null
                if (controller.applyImport(inspection)) onDone()
            }
        )
    }
}

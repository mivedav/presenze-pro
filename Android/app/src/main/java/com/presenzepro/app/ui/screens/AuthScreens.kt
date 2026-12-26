@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.presenzepro.app.app.AppInfo
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.BiometricAuth
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.services.BackupService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.MessageDialog
import com.presenzepro.app.ui.components.PrimaryButton
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.parseAmount
import com.presenzepro.app.ui.theme.AppTheme
import kotlin.math.max

@Composable
fun OnboardingScreen(vm: PresenzeViewModel) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) }
    var businessName by remember { mutableStateOf("") }
    var locationName by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("10") }
    var pin by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var enableLock by remember { mutableStateOf(true) }
    var enableBiometric by remember { mutableStateOf(false) }
    var enableDemo by remember { mutableStateOf(true) }
    var enableNotifications by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<PendingConfigImport?>(null) }

    val biometricAvailable = remember { BiometricAuth.isAvailable(context) }
    val biometryName = remember { BiometricAuth.biometryName(context) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.launch(
                block = {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes == null) {
                        errorMessage = "Impossibile leggere il file selezionato."
                    } else {
                        pendingImport = PendingConfigImport(bytes, BackupService.preview(bytes))
                    }
                },
                onError = { errorMessage = "Configurazione non valida: $it" }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(AppTheme.brandDark, AppTheme.brand)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(AppInfo.NAME, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Presenze, abbonamenti e corsi in un'unica app.",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            if (step == 0) {
                AppCard(padding = 20.dp) {
                    Text("La tua attività", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Inserisci i dati di base. Potrai aggiungere altre sedi in seguito.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Nome attività") },
                        placeholder = { Text("Es. Studio Fit Milano") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = locationName,
                        onValueChange = { locationName = it },
                        label = { Text("Prima sede") },
                        placeholder = { Text("Es. Sede Centro") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Città") },
                        placeholder = { Text("Es. Milano") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Prezzo ingresso singolo (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(
                        text = "Continua",
                        onClick = {
                            when {
                                businessName.trim().isEmpty() -> errorMessage = "Inserisci il nome dell'attività."
                                locationName.trim().isEmpty() -> errorMessage = "Inserisci il nome della prima sede."
                                else -> step = 1
                            }
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                    SecondaryButton(
                        text = "Importa configurazione",
                        icon = Icons.Default.Download,
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Hai già usato l'app su un altro dispositivo? Importa il file di configurazione esportato dalle Impostazioni per ritrovare sedi, iscritti, abbonamenti, corsi e preferenze.",
                        fontSize = 12.sp,
                        color = AppTheme.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                AppCard(padding = 20.dp) {
                    Text("Sicurezza e preferenze", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    ToggleRow(
                        title = "Proteggi l'app con un PIN",
                        subtitle = "Richiesto a ogni apertura.",
                        checked = enableLock,
                        onCheckedChange = { enableLock = it }
                    )

                    if (enableLock) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { value -> pin = value.filter(Char::isDigit).take(4) },
                            label = { Text("PIN di 4 cifre") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pinConfirm,
                            onValueChange = { value -> pinConfirm = value.filter(Char::isDigit).take(4) },
                            label = { Text("Conferma PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (biometricAvailable) {
                            Spacer(Modifier.height(8.dp))
                            ToggleRow(
                                title = "Sblocco con $biometryName",
                                subtitle = null,
                                checked = enableBiometric,
                                onCheckedChange = { enableBiometric = it }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        title = "Avvisi scadenze abbonamenti",
                        subtitle = "Notifiche locali prima della scadenza.",
                        checked = enableNotifications,
                        onCheckedChange = { enableNotifications = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    ToggleRow(
                        title = "Carica dati dimostrativi",
                        subtitle = "Due sedi, iscritti, abbonamenti e corsi di esempio.",
                        checked = enableDemo,
                        onCheckedChange = { enableDemo = it }
                    )

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryButton(
                            text = "Indietro",
                            onClick = { step = 0 },
                            modifier = Modifier.width(112.dp)
                        )
                        PrimaryButton(
                            text = "Inizia",
                            onClick = {
                                val trimmedBusiness = businessName.trim()
                                when {
                                    trimmedBusiness.isEmpty() -> errorMessage = "Inserisci il nome dell'attività."
                                    enableLock && pin.length != 4 -> errorMessage = "Il PIN deve avere 4 cifre."
                                    enableLock && pin != pinConfirm -> errorMessage = "I due PIN non coincidono."
                                    else -> {
                                        vm.launch {
                                            val location = LocationEntity(
                                                name = locationName.trim().ifEmpty { "Sede principale" },
                                                city = city.trim(),
                                                singleEntryPrice = max(parseAmount(priceText), 0.0)
                                            )
                                            vm.dao.upsertLocation(location)
                                            vm.stateStore.setBusinessName(trimmedBusiness)
                                            if (enableLock) {
                                                vm.stateStore.setPin(pin)
                                                vm.stateStore.setAppLockEnabled(true)
                                                vm.stateStore.setBiometricEnabled(enableBiometric && biometricAvailable)
                                            } else {
                                                vm.stateStore.setAppLockEnabled(false)
                                            }
                                            vm.stateStore.setDemoDataEnabled(enableDemo)
                                            vm.stateStore.setDemoSeedDone(false)
                                            vm.stateStore.setNotificationsEnabled(enableNotifications)
                                            vm.stateStore.setSelectedLocationId(location.id)
                                            vm.stateStore.completeOnboarding()
                                        }
                                        if (enableNotifications && Build.VERSION.SDK_INT >= 33) {
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    pendingImport?.let { pending ->
        ConfirmDialog(
            title = if (pending.preview.isPartial) "Importare le sezioni selezionate?" else "Importare la configurazione?",
            message = pending.preview.summaryText(),
            confirmText = if (pending.preview.isPartial) "Sostituisci sezioni e importa" else "Sostituisci e importa",
            destructive = true,
            onConfirm = {
                pendingImport = null
                vm.launch(
                    block = {
                        val result = BackupService.importData(vm.dao, pending.bytes)
                        vm.applyImportedConfiguration(result, completeOnboarding = true)
                        if (vm.dao.locations().isEmpty()) {
                            // Configurazione senza sedi: l'app resta utilizzabile e l'utente potrà crearne una.
                            vm.stateStore.setSelectedLocationId(null)
                        }
                        vm.rescheduleNotifications()
                        vm.toast.show("Configurazione importata")
                    },
                    onError = { errorMessage = "Importazione non riuscita: $it" }
                )
            },
            onDismiss = { pendingImport = null }
        )
    }

    errorMessage?.let { message ->
        MessageDialog(title = "Controlla i dati", message = message, onDismiss = { errorMessage = null })
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = AppTheme.secondaryText)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AppTheme.brand)
        )
    }
}

@Composable
fun LockScreen(vm: PresenzeViewModel, settings: AppSettings) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }
    var didTryBiometric by remember { mutableStateOf(false) }
    val biometricAvailable = remember { BiometricAuth.isAvailable(context) }
    val biometryName = remember { BiometricAuth.biometryName(context) }

    fun tryBiometric() {
        if (!settings.biometricEnabled || !biometricAvailable) return
        val activity = context as? FragmentActivity ?: return
        BiometricAuth.authenticate(activity) { success ->
            if (success) {
                pin = ""
                errorText = ""
                vm.unlock()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!didTryBiometric) {
            didTryBiometric = true
            tryBiometric()
        }
    }

    fun append(digit: String) {
        if (pin.length >= 4) return
        errorText = ""
        pin += digit
        if (pin.length == 4) {
            if (vm.stateStore.verifyPin(pin)) {
                pin = ""
                errorText = ""
                vm.unlock()
            } else {
                errorText = "PIN non corretto"
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(AppTheme.brandDark, AppTheme.brand)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(settings.displayBusinessName, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Inserisci il PIN per sbloccare", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (index < pin.length) Color.White else Color.White.copy(alpha = 0.25f))
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorText.ifEmpty { " " },
                color = Color(0xFFFFD54F),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                keys.chunked(3).forEach { rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        rowKeys.forEach { key ->
                            when (key) {
                                "" -> Spacer(Modifier.size(68.dp))
                                "⌫" -> Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .clickable {
                                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            errorText = ""
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Backspace, contentDescription = "Cancella", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                else -> Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { append(key) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(key, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (settings.biometricEnabled && biometricAvailable) {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { tryBiometric() }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sblocca con $biometryName", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

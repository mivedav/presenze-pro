@file:OptIn(ExperimentalMaterial3Api::class)

package com.presenzepro.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.ToastStyle
import com.presenzepro.app.domain.creditsDescription
import com.presenzepro.app.domain.displayName
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.fullAddress
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.isValidFor
import com.presenzepro.app.domain.planName
import com.presenzepro.app.domain.status
import com.presenzepro.app.domain.typeDescription
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.SubscriptionService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.ChipFilter
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.DatePickerField
import com.presenzepro.app.ui.components.DropdownField
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.InfoRow
import com.presenzepro.app.ui.components.LocationPicker
import com.presenzepro.app.ui.components.PrimaryButton
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.SearchField
import com.presenzepro.app.ui.components.SecondaryButton
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.ToggleRow
import com.presenzepro.app.ui.components.parseAmount
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun CheckInScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    onOpenMember: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val activeLocation = data.locations.firstOrNull { it.id == settings.selectedLocationId && it.isActive }
        ?: data.locations.firstOrNull { it.isActive }
        ?: data.locations.firstOrNull()

    val query = search.trimmed.lowercase()
    val activeMembers = data.members.filter { it.isActive }
    val filteredMembers = if (query.isEmpty()) activeMembers else activeMembers.filter { member ->
        member.fullName.lowercase().contains(query) ||
            member.phone.lowercase().contains(query) ||
            member.cardCode.lowercase().contains(query)
    }

    fun handleScan(code: String) {
        showScanner = false
        if (activeLocation == null) {
            scanError = "Nessuna sede attiva."
            return
        }
        val normalized = code.trimmed.uppercase()
        val member = activeMembers.firstOrNull { it.cardCode.uppercase() == normalized }
        if (member != null) {
            selectedMemberId = member.id
        } else {
            scanError = "Nessun iscritto attivo con tessera $code."
        }
    }

    ScreenScaffold(
        title = "Check-in",
        actions = {
            IconButton(onClick = { showScanner = true }) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scansiona tessera")
            }
            LocationPicker(
                selectedId = settings.selectedLocationId,
                locations = data.locations,
                onSelect = { vm.stateStore.setSelectedLocationId(it) }
            )
        }
    ) { padding ->
        if (activeLocation == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Default.LocationOn,
                    title = "Nessuna sede attiva",
                    message = "Aggiungi una sede dalle impostazioni per iniziare a registrare gli ingressi."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    // Banner sede
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppTheme.card)
                            .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(AppTheme.color(activeLocation.colorHex))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(activeLocation.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (activeLocation.fullAddress.isEmpty()) activeLocation.openingHours else activeLocation.fullAddress,
                                fontSize = 12.sp,
                                color = AppTheme.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Ingresso singolo", fontSize = 11.sp, color = AppTheme.secondaryText)
                            Text(activeLocation.singleEntryPrice.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                        }
                    }
                }
                item {
                    SearchField(
                        value = search,
                        onChange = { search = it },
                        placeholder = "Cerca per nome, telefono o tessera"
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Seleziona iscritto", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${filteredMembers.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.secondaryText)
                    }
                }
                if (filteredMembers.isEmpty()) {
                    item {
                        AppCard {
                            EmptyState(
                                icon = Icons.Default.Person,
                                title = "Nessun iscritto trovato",
                                message = "Prova con un altro nome, telefono o codice tessera."
                            )
                        }
                    }
                } else {
                    items(filteredMembers, key = { it.id }) { member ->
                        val membership = data.bestMembershipFor(member.id, activeLocation.id)
                        val plan = membership?.let { data.planOf(it) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppTheme.card)
                                .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                                .clickable { selectedMemberId = member.id }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(
                                initials = member.initials,
                                color = AppTheme.color(plan?.colorHex ?: "#0E7C6B")
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(member.fullName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (membership != null) "${membership.planName(plan)} · ${membership.creditsDescription(plan)}"
                                    else "Nessun abbonamento attivo",
                                    fontSize = 12.sp,
                                    color = AppTheme.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            if (membership != null) {
                                val isTime = plan?.type == PlanType.time
                                StatusBadge(
                                    text = if (isTime) "Attivo" else "${membership.creditsRemaining} ingressi",
                                    color = membership.status(plan).tint
                                )
                            } else {
                                StatusBadge(text = "Nessuno", color = Color(0xFF9CA3AF))
                            }
                        }
                    }
                }

                item {
                    val todays = CheckInService.checkInsToday(data.checkIns, activeLocation.id)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Ingressi di oggi", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${todays.size}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                        }
                        AppCard(padding = 12.dp) {
                            if (todays.isEmpty()) {
                                Text("Nessun ingresso registrato oggi in questa sede.", fontSize = 14.sp, color = AppTheme.secondaryText)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    todays.take(20).forEach { checkIn ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                checkIn.date.shortTime(),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppTheme.secondaryText,
                                                modifier = Modifier.width(46.dp)
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    checkIn.displayName(data.member(checkIn.memberId)),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    checkIn.kind.title + if (checkIn.amountPaid > 0) " · ${checkIn.amountPaid.euro()}" else "",
                                                    fontSize = 12.sp,
                                                    color = AppTheme.secondaryText
                                                )
                                            }
                                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = checkIn.kind.tint, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedMemberId?.let { id ->
        if (activeLocation != null) {
            CheckInSheetDialog(
                vm = vm,
                data = data,
                settings = settings,
                memberId = id,
                locationId = activeLocation.id,
                onDismiss = { selectedMemberId = null },
                onOpenMember = onOpenMember
            )
        }
    }

    if (showScanner) {
        QrScannerDialog(
            onCode = { handleScan(it) },
            onDismiss = { showScanner = false }
        )
    }

    scanError?.let { message ->
        ConfirmDialog(
            title = "Tessera non riconosciuta",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { scanError = null }
        )
    }
}

@Composable
fun QrScannerDialog(onCode: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(title = "Scansiona tessera", onBack = onDismiss) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (hasPermission) {
                    CameraScanner(onCode = onCode)
                } else {
                    EmptyState(
                        icon = Icons.Default.QrCodeScanner,
                        title = "Scanner non disponibile",
                        message = "Consenti l'accesso alla fotocamera per scansionare il QR, oppure usa la ricerca manuale per registrare l'ingresso."
                    )
                }
                // Mirino
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(220.dp)
                        .border(3.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(24.dp))
                )
            }
        }
    }
}

@Composable
private fun CameraScanner(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val handled = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val executor = ContextCompat.getMainExecutor(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val options = BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .build()
                    val scanner = BarcodeScanning.getClient(options)
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage == null || handled.get()) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(input)
                            .addOnSuccessListener { barcodes ->
                                val value = barcodes.firstNotNullOfOrNull { it.rawValue }
                                if (!value.isNullOrBlank() && handled.compareAndSet(false, true)) {
                                    onCode(value)
                                }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (_: Exception) {
                }
            }, executor)
            previewView
        }
    )
}

@Composable
fun CheckInSheetDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    memberId: String,
    locationId: String,
    onDismiss: () -> Unit,
    onOpenMember: (String) -> Unit
) {
    val member = data.member(memberId)
    val location = data.location(locationId)
    if (member == null || location == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showSellEntry by remember { mutableStateOf(false) }
    var showSellMembership by remember { mutableStateOf(false) }

    val validMembership = data.bestMembershipFor(member.id, location.id)
    val validPlan = validMembership?.let { data.planOf(it) }
    val fallbackMembership = data.membershipsOf(member.id)
        .filter { !it.isCancelled }
        .sortedByDescending { it.endDate ?: Long.MAX_VALUE }
        .firstOrNull()
    val fallbackPlan = fallbackMembership?.let { data.planOf(it) }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(title = "Check-in", onBack = onDismiss) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Intestazione iscritto
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            initials = member.initials,
                            color = AppTheme.color(validPlan?.colorHex ?: "#0E7C6B"),
                            size = 56.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(member.fullName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (member.phone.isEmpty()) member.cardCode else "${member.phone} · ${member.cardCode}",
                                fontSize = 12.sp,
                                color = AppTheme.secondaryText
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = AppTheme.color(location.colorHex),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(location.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.color(location.colorHex))
                            }
                        }
                    }
                }

                // Abbonamento
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CreditCard, contentDescription = null, tint = AppTheme.secondaryText, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Abbonamento", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.secondaryText, modifier = Modifier.weight(1f))
                            if (validMembership != null) {
                                val status = validMembership.status(validPlan)
                                StatusBadge(text = status.title, color = status.tint)
                            }
                        }
                        if (validMembership != null) {
                            Text(validMembership.planName(validPlan), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            InfoRow(Icons.Default.VerifiedUser, "Residuo", validMembership.creditsDescription(validPlan))
                            InfoRow(Icons.Default.CreditCard, "Scadenza", validMembership.expiryDescription())
                        } else if (fallbackMembership != null) {
                            Text(fallbackMembership.planName(fallbackPlan), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val status = fallbackMembership.status(fallbackPlan)
                                StatusBadge(text = status.title, color = status.tint)
                                StatusBadge(text = "Non valido qui", color = AppTheme.danger)
                            }
                            Text(
                                fallbackDetails(fallbackMembership, fallbackPlan, data, location),
                                fontSize = 13.sp,
                                color = AppTheme.secondaryText
                            )
                        } else {
                            Text("Nessun abbonamento", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Questo iscritto non ha abbonamenti registrati. Vendi un abbonamento o un ingresso singolo.",
                                fontSize = 13.sp,
                                color = AppTheme.secondaryText
                            )
                        }
                    }
                }

                // Azioni
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (validMembership != null) {
                        PrimaryButton(
                            text = "Registra ingresso",
                            icon = Icons.Default.VerifiedUser,
                            onClick = {
                                vm.launch(
                                    block = {
                                        CheckInService.checkIn(
                                            dao = vm.dao,
                                            member = member,
                                            location = location,
                                            membership = validMembership,
                                            blockDuplicates = settings.blockDuplicateCheckIn,
                                            operatorName = settings.operatorName
                                        )
                                        vm.toast.show("Ingresso registrato")
                                        onDismiss()
                                    },
                                    onError = { errorMessage = it }
                                )
                            }
                        )
                    } else {
                        PrimaryButton(
                            text = "Vendi abbonamento",
                            icon = Icons.Default.CreditCard,
                            onClick = { showSellMembership = true }
                        )
                    }
                    SecondaryButton(
                        text = "Vendi ingresso singolo",
                        icon = Icons.Default.VerifiedUser,
                        onClick = { showSellEntry = true }
                    )
                    if (validMembership != null) {
                        SecondaryButton(
                            text = "Vendi nuovo abbonamento",
                            icon = Icons.Default.CreditCard,
                            onClick = { showSellMembership = true }
                        )
                    }
                    SecondaryButton(
                        text = "Apri scheda iscritto",
                        icon = Icons.Default.Person,
                        onClick = {
                            onDismiss()
                            onOpenMember(member.id)
                        }
                    )
                }
            }
        }
    }

    if (showSellEntry) {
        SellSingleEntryDialog(
            vm = vm,
            data = data,
            settings = settings,
            preselectedMemberId = member.id,
            onDismiss = { showSellEntry = false }
        )
    }
    if (showSellMembership) {
        SellMembershipDialog(
            vm = vm,
            data = data,
            settings = settings,
            preselectedMember = member,
            preselectedPlanId = validMembership?.planId,
            onDismiss = { showSellMembership = false }
        )
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Check-in non riuscito",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

private fun fallbackDetails(
    membership: com.presenzepro.app.data.MembershipEntity,
    plan: com.presenzepro.app.data.MembershipPlanEntity?,
    data: AppData,
    location: LocationEntity
): String {
    if (!membership.isValidFor(plan, location.id)) {
        return "Il piano ${membership.planName(plan)} non include la sede ${location.name}."
    }
    return when (membership.status(plan)) {
        MembershipStatus.expired -> "Abbonamento scaduto: ${membership.expiryDescription()}."
        MembershipStatus.exhausted -> "Crediti esauriti: ${membership.creditsDescription(plan)}."
        MembershipStatus.suspended -> "Abbonamento sospeso. Riattivalo dalla scheda iscritto."
        MembershipStatus.cancelled -> "Abbonamento annullato."
        else -> membership.expiryDescription()
    }
}

@Composable
fun SellSingleEntryDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    preselectedMemberId: String? = null,
    onDismiss: () -> Unit
) {
    val activeLocations = data.locations.filter { it.isActive }
    var useGuest by remember { mutableStateOf(preselectedMemberId == null) }
    var selectedMemberId by remember { mutableStateOf(preselectedMemberId) }
    var showPicker by remember { mutableStateOf(false) }
    var guestName by remember { mutableStateOf("") }
    val defaultLocation = activeLocations.firstOrNull { it.id == settings.selectedLocationId } ?: activeLocations.firstOrNull()
    var locationId by remember { mutableStateOf(defaultLocation?.id) }
    var amountText by remember { mutableStateOf((defaultLocation?.singleEntryPrice ?: 0.0).toString()) }
    var method by remember { mutableStateOf(PaymentMethod.cash) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedMember = data.member(selectedMemberId)
    val selectedLocation = activeLocations.firstOrNull { it.id == locationId }

    fun submit() {
        val location = selectedLocation
        if (location == null) {
            errorMessage = "Seleziona una sede."
            return
        }
        val member = if (useGuest) null else selectedMember
        if (!useGuest && member == null) {
            errorMessage = "Seleziona un iscritto."
            return
        }
        if (useGuest && guestName.trimmed.isEmpty()) {
            errorMessage = "Inserisci il nome dell'ospite."
            return
        }
        val amount = maxOf(parseAmount(amountText), 0.0)
        vm.launch(
            block = {
                CheckInService.sellSingleEntry(
                    dao = vm.dao,
                    member = member,
                    guestName = if (useGuest) guestName else "",
                    location = location,
                    amount = amount,
                    method = method,
                    operatorName = settings.operatorName
                )
                vm.toast.show("Ingresso singolo registrato")
                onDismiss()
            },
            onError = { errorMessage = it }
        )
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(title = "Ingresso singolo", onBack = onDismiss) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Cliente")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipFilter(title = "Iscritto", selected = !useGuest, onClick = { useGuest = false })
                    ChipFilter(title = "Ospite", selected = useGuest, onClick = { useGuest = true })
                }
                if (useGuest) {
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it },
                        label = { Text("Nome e cognome ospite") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppTheme.card)
                            .border(1.dp, AppTheme.separator, RoundedCornerShape(12.dp))
                            .clickable { showPicker = true }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Iscritto", fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(
                            selectedMember?.fullName ?: "Seleziona",
                            fontSize = 14.sp,
                            color = if (selectedMember == null) AppTheme.secondaryText else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (activeLocations.isEmpty()) {
                    Text("Nessuna sede disponibile. Aggiungi una sede dalle impostazioni.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    DropdownField(
                        label = "Sede",
                        options = activeLocations.map { it.id to it.name },
                        selected = locationId,
                        onSelect = { newId ->
                            locationId = newId
                            activeLocations.firstOrNull { it.id == newId }?.let { amountText = it.singleEntryPrice.toString() }
                        }
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Importo (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownField(
                        label = "Metodo di pagamento",
                        options = PaymentMethod.entries.map { it.name to it.title },
                        selected = method.name,
                        onSelect = { key -> method = PaymentMethod.entries.firstOrNull { it.name == key } ?: method }
                    )
                }

                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = "Registra pagamento e ingresso",
                    onClick = { submit() },
                    enabled = activeLocations.isNotEmpty()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showPicker) {
        MemberPickerDialog(
            data = data,
            onSelect = { member ->
                selectedMemberId = member.id
                useGuest = false
            },
            onDismiss = { showPicker = false }
        )
    }

    errorMessage?.let { message ->
        ConfirmDialog(title = "Attenzione", message = message, confirmText = "OK", onConfirm = {}, onDismiss = { errorMessage = null })
    }
}

@Composable
fun SellMembershipDialog(
    vm: PresenzeViewModel,
    data: AppData,
    settings: com.presenzepro.app.app.AppSettings,
    preselectedMember: MemberEntity? = null,
    preselectedPlanId: String? = null,
    onDismiss: () -> Unit
) {
    val activeLocations = data.locations.filter { it.isActive }
    val activePlans = data.plans.filter { it.isActive }

    fun plansForLocation(locId: String?): List<com.presenzepro.app.data.MembershipPlanEntity> =
        if (locId == null) activePlans else activePlans.filter { it.isValidFor(locId) }

    var selectedMemberId by remember { mutableStateOf(preselectedMember?.id) }
    var showPicker by remember { mutableStateOf(false) }
    val defaultLocation = activeLocations.firstOrNull { it.id == settings.selectedLocationId } ?: activeLocations.firstOrNull()
    var locationId by remember { mutableStateOf(defaultLocation?.id) }
    val initialPlan = run {
        val forLocation = plansForLocation(defaultLocation?.id)
        forLocation.firstOrNull { it.id == preselectedPlanId } ?: forLocation.firstOrNull() ?: activePlans.firstOrNull()
    }
    var planId by remember { mutableStateOf(initialPlan?.id) }
    var startDate by remember { mutableStateOf(now().startOfDay()) }
    var priceText by remember { mutableStateOf((initialPlan?.price ?: 0.0).toString()) }
    var method by remember { mutableStateOf(PaymentMethod.cash) }
    var registerCheckIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedMember = data.member(selectedMemberId)
    val selectedPlan = data.plans.firstOrNull { it.id == planId }
    val availablePlans = plansForLocation(locationId)
    val selectedLocation = activeLocations.firstOrNull { it.id == locationId }

    val expiryPreview = run {
        val plan = selectedPlan ?: return@run "—"
        val start = startDate.startOfDay()
        val end: Long? = when (plan.type) {
            PlanType.time -> start.addDaysKeepingTime(maxOf(plan.durationDays, 1))
            PlanType.credits -> if (plan.validityDays > 0) start.addDaysKeepingTime(plan.validityDays) else null
        }
        end?.shortDate() ?: "Nessuna scadenza"
    }

    fun submit() {
        val member = selectedMember
        if (member == null) {
            errorMessage = "Seleziona un iscritto."
            return
        }
        val plan = selectedPlan
        if (plan == null) {
            errorMessage = "Seleziona un piano."
            return
        }
        val location = selectedLocation
        if (location == null) {
            errorMessage = "Seleziona una sede."
            return
        }
        val start = startDate.startOfDay()
        val price = maxOf(parseAmount(priceText), 0.0)
        vm.launch(
            block = {
                val membership = SubscriptionService.sell(
                    dao = vm.dao,
                    member = member,
                    plan = plan,
                    location = location,
                    startDate = start,
                    price = price,
                    method = method,
                    operatorName = settings.operatorName
                )
                if (registerCheckIn && start <= now().startOfDay()) {
                    try {
                        CheckInService.checkIn(
                            dao = vm.dao,
                            member = member,
                            location = location,
                            membership = membership,
                            blockDuplicates = settings.blockDuplicateCheckIn,
                            operatorName = settings.operatorName
                        )
                        vm.toast.show("Abbonamento venduto e ingresso registrato")
                    } catch (e: Exception) {
                        vm.toast.show(
                            "Abbonamento venduto. Ingresso non registrato: ${(e as? com.presenzepro.app.domain.AppError)?.userMessage ?: e.message.orEmpty()}",
                            ToastStyle.info
                        )
                    }
                } else {
                    vm.toast.show("Abbonamento venduto")
                }
                onDismiss()
            },
            onError = { errorMessage = it }
        )
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (preselectedMember == null) "Nuovo abbonamento" else "Vendi abbonamento",
            onBack = onDismiss
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Iscritto")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.card)
                        .border(1.dp, AppTheme.separator, RoundedCornerShape(12.dp))
                        .clickable { showPicker = true }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Iscritto", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(
                        selectedMember?.fullName ?: "Seleziona",
                        fontSize = 14.sp,
                        color = if (selectedMember == null) AppTheme.secondaryText else MaterialTheme.colorScheme.onSurface
                    )
                }

                FieldLabel("Abbonamento")
                if (activeLocations.isEmpty()) {
                    Text("Nessuna sede disponibile. Aggiungi una sede dalle impostazioni.", fontSize = 14.sp, color = AppTheme.secondaryText)
                } else {
                    DropdownField(
                        label = "Sede",
                        options = activeLocations.map { it.id to it.name },
                        selected = locationId,
                        onSelect = { newId ->
                            locationId = newId
                            val current = data.plans.firstOrNull { it.id == planId }
                            if (current == null || !current.isValidFor(newId ?: "")) {
                                val first = plansForLocation(newId).firstOrNull()
                                planId = first?.id
                                priceText = (first?.price ?: 0.0).toString()
                            }
                        }
                    )
                    if (availablePlans.isEmpty()) {
                        Text("Nessun piano attivo valido per questa sede. Creane uno nel listino.", fontSize = 14.sp, color = AppTheme.secondaryText)
                    } else {
                        DropdownField(
                            label = "Piano",
                            options = availablePlans.map { it.id to "${it.name} · ${it.price.euro()}" },
                            selected = planId,
                            onSelect = { newId ->
                                planId = newId
                                data.plans.firstOrNull { it.id == newId }?.let { priceText = it.price.toString() }
                            }
                        )
                    }
                    selectedPlan?.let { plan ->
                        Text(plan.typeDescription, fontSize = 13.sp, color = AppTheme.secondaryText)
                    }
                    DatePickerField(label = "Data inizio", millis = startDate, onChange = { startDate = it })
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Prezzo (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownField(
                        label = "Metodo di pagamento",
                        options = PaymentMethod.entries.map { it.name to it.title },
                        selected = method.name,
                        onSelect = { key -> method = PaymentMethod.entries.firstOrNull { it.name == key } ?: method }
                    )
                }

                FieldLabel("Riepilogo")
                AppCard(padding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow(Icons.Default.CreditCard, "Scadenza", expiryPreview)
                        InfoRow(Icons.Default.VerifiedUser, "Totale da incassare", maxOf(parseAmount(priceText), 0.0).euro())
                        if (startDate.startOfDay() <= now().startOfDay()) {
                            ToggleRow(
                                title = "Registra anche l'ingresso di oggi",
                                checked = registerCheckIn,
                                onCheckedChange = { registerCheckIn = it }
                            )
                        }
                    }
                }

                PrimaryButton(
                    text = "Conferma e incassa",
                    onClick = { submit() },
                    enabled = activeLocations.isNotEmpty() && selectedMember != null && selectedPlan != null
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showPicker) {
        MemberPickerDialog(
            data = data,
            onSelect = { member -> selectedMemberId = member.id },
            onDismiss = { showPicker = false }
        )
    }

    errorMessage?.let { message ->
        ConfirmDialog(title = "Attenzione", message = message, confirmText = "OK", onConfirm = {}, onDismiss = { errorMessage = null })
    }
}

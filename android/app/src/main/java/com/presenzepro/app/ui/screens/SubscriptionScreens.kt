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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.trimmed
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.canFreeze
import com.presenzepro.app.domain.creditsDescription
import com.presenzepro.app.domain.expiryDescription
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.initials
import com.presenzepro.app.domain.planName
import com.presenzepro.app.domain.status
import com.presenzepro.app.domain.typeDescription
import com.presenzepro.app.services.SubscriptionService
import com.presenzepro.app.ui.components.AppCard
import com.presenzepro.app.ui.components.Avatar
import com.presenzepro.app.ui.components.ChipFilter
import com.presenzepro.app.ui.components.ChipRow
import com.presenzepro.app.ui.components.ColorPalettePicker
import com.presenzepro.app.ui.components.ConfirmDialog
import com.presenzepro.app.ui.components.EmptyState
import com.presenzepro.app.ui.components.FieldLabel
import com.presenzepro.app.ui.components.FullScreenDialog
import com.presenzepro.app.ui.components.ScreenScaffold
import com.presenzepro.app.ui.components.StatusBadge
import com.presenzepro.app.ui.components.ToggleRow
import com.presenzepro.app.ui.components.parseAmount
import com.presenzepro.app.ui.theme.AppTheme
import com.presenzepro.app.ui.theme.tint

private enum class MembershipFilterOption(val title: String) {
    all("Tutte"),
    active("Attive"),
    expiring("In scadenza"),
    expired("Scadute o esaurite"),
    suspended("Sospese")
}

private fun sortPriority(status: MembershipStatus): Int = when (status) {
    MembershipStatus.expiring -> 0
    MembershipStatus.active -> 1
    MembershipStatus.suspended -> 2
    MembershipStatus.expired -> 3
    MembershipStatus.exhausted -> 4
    MembershipStatus.cancelled -> 5
}

@Composable
fun MembershipsScreen(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenMember: (String) -> Unit
) {
    var filter by remember { mutableStateOf(MembershipFilterOption.all) }
    var renewTarget by remember { mutableStateOf<Pair<MemberEntity, MembershipPlanEntity?>?>(null) }
    var cancelTarget by remember { mutableStateOf<MembershipEntity?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }

    val current = now()
    val filtered = data.memberships
        .filter { membership ->
            val status = membership.status(data.planOf(membership), current)
            when (filter) {
                MembershipFilterOption.all -> true
                MembershipFilterOption.active -> status == MembershipStatus.active || status == MembershipStatus.expiring
                MembershipFilterOption.expiring -> status == MembershipStatus.expiring
                MembershipFilterOption.expired -> status == MembershipStatus.expired || status == MembershipStatus.exhausted
                MembershipFilterOption.suspended -> status == MembershipStatus.suspended
            }
        }
        .sortedWith(
            compareBy<MembershipEntity> { sortPriority(it.status(data.planOf(it), current)) }
                .thenBy { it.endDate ?: Long.MAX_VALUE }
        )

    ScreenScaffold(title = "Abbonamenti", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Spacer(Modifier.height(4.dp))
            ChipRow {
                MembershipFilterOption.entries.forEach { option ->
                    ChipFilter(title = option.title, selected = filter == option, onClick = { filter = option })
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Default.CreditCard,
                        title = "Nessun abbonamento",
                        message = "Non ci sono abbonamenti in questa categoria."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { membership ->
                        val member = data.member(membership.memberId)
                        val plan = data.planOf(membership)
                        val status = membership.status(plan, current)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppTheme.card)
                                .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                                .clickable { member?.let { onOpenMember(it.id) } }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(
                                initials = member?.initials ?: "?",
                                color = AppTheme.color(plan?.colorHex ?: "#0E7C6B"),
                                size = 40.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    member?.fullName ?: "Iscritto non disponibile",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${membership.planName(plan)} · ${membership.creditsDescription(plan)}",
                                    fontSize = 12.sp,
                                    color = AppTheme.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    membership.expiryDescription(current),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = status.tint
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            StatusBadge(text = status.title, color = status.tint)
                            Box {
                                IconButton(onClick = { menuId = membership.id }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Azioni abbonamento", tint = AppTheme.secondaryText)
                                }
                                DropdownMenu(expanded = menuId == membership.id, onDismissRequest = { menuId = null }) {
                                    if (member != null) {
                                        DropdownMenuItem(
                                            text = { Text("Rinnova") },
                                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                            onClick = {
                                                menuId = null
                                                renewTarget = member to plan
                                            }
                                        )
                                    }
                                    if (membership.isSuspended) {
                                        DropdownMenuItem(
                                            text = { Text("Riattiva") },
                                            leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                                            onClick = {
                                                menuId = null
                                                vm.launch {
                                                    SubscriptionService.unfreeze(vm.dao, membership)
                                                    vm.toast.show("Abbonamento riattivato")
                                                }
                                            }
                                        )
                                    } else if (membership.canFreeze(plan) &&
                                        (status == MembershipStatus.active || status == MembershipStatus.expiring)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Sospendi") },
                                            leadingIcon = { Icon(Icons.Default.Pause, null) },
                                            onClick = {
                                                menuId = null
                                                vm.launch {
                                                    SubscriptionService.freeze(vm.dao, membership)
                                                    vm.toast.show("Abbonamento sospeso")
                                                }
                                            }
                                        )
                                    }
                                    if (status == MembershipStatus.active ||
                                        status == MembershipStatus.expiring ||
                                        status == MembershipStatus.suspended
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Annulla abbonamento", color = AppTheme.danger) },
                                            leadingIcon = { Icon(Icons.Default.Cancel, null, tint = AppTheme.danger) },
                                            onClick = {
                                                menuId = null
                                                cancelTarget = membership
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renewTarget?.let { (member, plan) ->
        SellMembershipDialog(
            vm = vm,
            data = data,
            settings = settings,
            preselectedMember = member,
            preselectedPlanId = plan?.id,
            onDismiss = { renewTarget = null }
        )
    }

    cancelTarget?.let { membership ->
        ConfirmDialog(
            title = "Annullare l'abbonamento?",
            message = "L'abbonamento verrà disattivato ma resterà nello storico dell'iscritto.",
            confirmText = "Annulla abbonamento",
            destructive = true,
            onConfirm = {
                vm.launch {
                    SubscriptionService.cancel(vm.dao, membership)
                    vm.toast.show("Abbonamento annullato")
                }
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

// ------------------------------------------------------------------- Listino piani

@Composable
fun PlansScreen(
    vm: PresenzeViewModel,
    data: AppData,
    onBack: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MembershipPlanEntity?>(null) }
    var deleting by remember { mutableStateOf<MembershipPlanEntity?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }

    val plans = data.plans.sortedBy { it.name.lowercase() }

    ScreenScaffold(
        title = "Listino e piani",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nuovo piano")
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (plans.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.FormatListBulleted,
                    title = "Nessun piano",
                    message = "Crea il primo piano di abbonamento con il pulsante +.",
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(plans, key = { it.id }) { plan ->
                        val color = AppTheme.color(plan.colorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppTheme.card)
                                .border(1.dp, Color(0x0D0F172A), RoundedCornerShape(16.dp))
                                .clickable { editing = plan }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(color.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (plan.type == PlanType.credits) Icons.Default.ConfirmationNumber else Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(plan.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!plan.isActive) StatusBadge(text = "Disattivo", color = Color(0xFF9CA3AF))
                                }
                                Text(plan.typeDescription, fontSize = 12.sp, color = AppTheme.secondaryText)
                                Text(planLocationsText(plan, data), fontSize = 11.sp, color = AppTheme.secondaryText)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(plan.price.euro(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.brand)
                                Text(plan.type.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AppTheme.secondaryText)
                            }
                            Box {
                                IconButton(onClick = { menuId = plan.id }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Azioni piano", tint = AppTheme.secondaryText)
                                }
                                DropdownMenu(expanded = menuId == plan.id, onDismissRequest = { menuId = null }) {
                                    DropdownMenuItem(
                                        text = { Text("Elimina", color = AppTheme.danger) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = AppTheme.danger) },
                                        onClick = {
                                            menuId = null
                                            deleting = plan
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNew) {
        PlanFormDialog(vm, data, plan = null, onDismiss = { showNew = false })
    }
    editing?.let { plan ->
        PlanFormDialog(vm, data, plan = plan, onDismiss = { editing = null })
    }
    deleting?.let { plan ->
        ConfirmDialog(
            title = "Eliminare il piano?",
            message = "Il piano ${plan.name} non sarà più disponibile per la vendita. Gli abbonamenti già venduti restano archiviati.",
            confirmText = "Elimina piano",
            destructive = true,
            onConfirm = {
                vm.launch {
                    vm.dao.deletePlan(plan)
                    vm.toast.show("Piano eliminato")
                }
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

private fun planLocationsText(plan: MembershipPlanEntity, data: AppData): String {
    if (plan.allowedLocationIDs.isEmpty()) return "Valido in tutte le sedi"
    val names = data.locations.filter { plan.allowedLocationIDs.contains(it.id) }.map { it.name }
    return if (names.isEmpty()) "Valido in tutte le sedi" else "Sedi: ${names.joinToString(", ")}"
}

@Composable
fun PlanFormDialog(
    vm: PresenzeViewModel,
    data: AppData,
    plan: MembershipPlanEntity?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(plan?.name ?: "") }
    var type by remember { mutableStateOf(plan?.type ?: PlanType.time) }
    var priceText by remember { mutableStateOf(plan?.price?.toString() ?: "0") }
    var credits by remember { mutableIntStateOf(maxOf(plan?.credits ?: 10, 1)) }
    var durationDays by remember { mutableIntStateOf(maxOf(plan?.durationDays ?: 30, 1)) }
    var validityDays by remember { mutableIntStateOf(plan?.validityDays ?: 0) }
    var graceDays by remember { mutableIntStateOf(plan?.graceDays ?: 0) }
    var maxFreezes by remember { mutableIntStateOf(plan?.maxFreezes ?: 1) }
    var allowedLocationIds by remember { mutableStateOf(plan?.allowedLocationIDs ?: emptyList()) }
    var colorHex by remember { mutableStateOf(plan?.colorHex ?: "#0E7C6B") }
    var notes by remember { mutableStateOf(plan?.notes ?: "") }
    var isActive by remember { mutableStateOf(plan?.isActive ?: true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun save() {
        val trimmedName = name.trimmed
        if (trimmedName.isEmpty()) {
            errorMessage = "Inserisci il nome del piano."
            return
        }
        val price = parseAmount(priceText)
        if (price < 0) {
            errorMessage = "Il prezzo non può essere negativo."
            return
        }
        val updated = plan?.copy(
            name = trimmedName,
            price = price,
            credits = if (type == PlanType.credits) credits else 0,
            durationDays = if (type == PlanType.time) durationDays else 0,
            validityDays = if (type == PlanType.credits) validityDays else 0,
            graceDays = graceDays,
            maxFreezes = maxFreezes,
            allowedLocationIDs = allowedLocationIds,
            colorHex = colorHex,
            notes = notes,
            isActive = isActive
        ) ?: MembershipPlanEntity(
            name = trimmedName,
            type = type,
            price = price,
            credits = if (type == PlanType.credits) credits else 0,
            durationDays = if (type == PlanType.time) durationDays else 0,
            validityDays = if (type == PlanType.credits) validityDays else 0,
            graceDays = graceDays,
            maxFreezes = maxFreezes,
            allowedLocationIDs = allowedLocationIds,
            colorHex = colorHex,
            notes = notes,
            isActive = isActive,
            createdAt = now()
        )
        vm.launch {
            vm.dao.upsertPlan(updated)
            vm.toast.show(if (plan == null) "Piano creato" else "Piano aggiornato")
        }
        onDismiss()
    }

    FullScreenDialog(onDismiss = onDismiss) {
        ScreenScaffold(
            title = if (plan == null) "Nuovo piano" else "Modifica piano",
            onBack = onDismiss,
            actions = {
                TextButton(onClick = { save() }) {
                    Text("Salva", fontWeight = FontWeight.SemiBold, color = AppTheme.brand)
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FieldLabel("Piano")
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome del piano") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanType.entries.forEach { item ->
                        ChipFilter(
                            title = item.title,
                            selected = type == item,
                            onClick = { if (plan == null) type = item }
                        )
                    }
                }
                Text(type.shortDescription, fontSize = 12.sp, color = AppTheme.secondaryText)
                if (plan != null) {
                    Text("Il tipo di piano non è modificabile dopo la creazione.", fontSize = 11.sp, color = AppTheme.secondaryText)
                }
                ToggleRow(title = "Piano attivo", checked = isActive, onCheckedChange = { isActive = it })

                FieldLabel("Prezzo e validità")
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Prezzo (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == PlanType.credits) {
                    StepperRow(
                        label = "Ingressi inclusi: $credits",
                        onDecrease = { credits = (credits - 1).coerceAtLeast(1) },
                        onIncrease = { credits = (credits + 1).coerceAtMost(200) }
                    )
                    StepperRow(
                        label = "Validità: ${if (validityDays == 0) "nessuna scadenza" else "$validityDays giorni"}",
                        onDecrease = { validityDays = (validityDays - 30).coerceAtLeast(0) },
                        onIncrease = { validityDays = (validityDays + 30).coerceAtMost(730) }
                    )
                } else {
                    StepperRow(
                        label = "Durata: $durationDays giorni",
                        onDecrease = { durationDays = (durationDays - 1).coerceAtLeast(1) },
                        onIncrease = { durationDays = (durationDays + 1).coerceAtMost(730) }
                    )
                }
                StepperRow(
                    label = "Tolleranza scadenza: $graceDays giorni",
                    onDecrease = { graceDays = (graceDays - 1).coerceAtLeast(0) },
                    onIncrease = { graceDays = (graceDays + 1).coerceAtMost(30) }
                )
                StepperRow(
                    label = "Sospensioni incluse: $maxFreezes",
                    onDecrease = { maxFreezes = (maxFreezes - 1).coerceAtLeast(0) },
                    onIncrease = { maxFreezes = (maxFreezes + 1).coerceAtMost(10) }
                )

                FieldLabel("Sedi valide")
                val activeLocations = data.locations.filter { it.isActive }
                if (activeLocations.isEmpty()) {
                    Text("Nessuna sede configurata.", fontSize = 13.sp, color = AppTheme.secondaryText)
                } else {
                    activeLocations.forEach { location ->
                        ToggleRow(
                            title = location.name,
                            checked = allowedLocationIds.contains(location.id),
                            onCheckedChange = { checked ->
                                allowedLocationIds = if (checked) allowedLocationIds + location.id else allowedLocationIds - location.id
                            }
                        )
                    }
                }
                Text("Se non selezioni alcuna sede, il piano è valido in tutte.", fontSize = 12.sp, color = AppTheme.secondaryText)

                FieldLabel("Colore")
                ColorPalettePicker(selectedHex = colorHex, onSelect = { colorHex = it })

                FieldLabel("Note")
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("Descrizione o condizioni") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    errorMessage?.let { message ->
        ConfirmDialog(
            title = "Controlla i dati",
            message = message,
            confirmText = "OK",
            onConfirm = {},
            onDismiss = { errorMessage = null }
        )
    }
}

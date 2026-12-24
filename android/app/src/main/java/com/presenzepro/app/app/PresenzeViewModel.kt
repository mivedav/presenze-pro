package com.presenzepro.app.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.observeAppData
import com.presenzepro.app.domain.AppError
import com.presenzepro.app.domain.ToastStyle
import com.presenzepro.app.services.BackupImportResult
import com.presenzepro.app.services.NotificationService
import com.presenzepro.app.services.SeedData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel unico dell'app: espone il database Room come flusso reattivo, le preferenze,
 * lo stato di blocco e un contesto coroutine per le operazioni di scrittura.
 */
class PresenzeViewModel(application: Application) : AndroidViewModel(application) {
    val dao: AppDao = AppDatabase.get(application).dao()
    val stateStore = StateStore(application)
    val toast = ToastController(viewModelScope)

    val settings: StateFlow<AppSettings> = stateStore.state
    val data: StateFlow<AppData?> = observeAppData(dao)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /**
     * Esegue un'operazione sul database nel coroutine scope del ViewModel.
     * Il blocco è l'ultimo parametro così è possibile usare la sintassi `vm.launch { ... }`.
     */
    fun launch(onError: ((String) -> Unit)? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                val message = (e as? AppError)?.userMessage
                    ?: e.message?.takeIf { it.isNotBlank() }
                    ?: "Operazione non riuscita."
                if (onError != null) onError(message) else toast.show(message, ToastStyle.error)
            }
        }
    }

    fun lockIfNeeded() {
        val s = settings.value
        if (s.onboardingCompleted && s.appLockEnabled && s.hasPin) {
            _locked.value = true
        }
    }

    fun unlock() {
        _locked.value = false
    }

    fun seedIfNeeded() {
        viewModelScope.launch {
            SeedData.seedIfNeeded(dao, stateStore)
            rescheduleNotifications()
        }
    }

    fun rescheduleNotifications() {
        val s = settings.value
        if (!s.notificationsEnabled) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            NotificationService.scheduleAll(
                context = app,
                memberships = dao.memberships(),
                plans = dao.plans(),
                members = dao.members(),
                leadDays = s.leadDays,
                lowCreditsThreshold = s.lowCreditThreshold
            )
        }
    }

    fun cancelNotifications() {
        NotificationService.cancelAll(getApplication())
    }

    /**
     * Dopo un'importazione valida applica le preferenze portabili del file (o mantiene le
     * attuali per un backup v1) e verifica che la sede selezionata esista ancora.
     */
    fun applyImportedConfiguration(result: BackupImportResult, completeOnboarding: Boolean = false) {
        val current = stateStore.state.value
        val imported = result.settings
        val requestedLocation = imported?.selectedLocationId ?: current.selectedLocationId
        stateStore.restoreConfiguration(
            businessName = imported?.businessName ?: current.businessName,
            operatorName = imported?.operatorName ?: current.operatorName,
            leadDays = imported?.leadDays ?: current.leadDays,
            lowCreditThreshold = imported?.lowCreditThreshold ?: current.lowCreditThreshold,
            blockDuplicateCheckIn = imported?.blockDuplicateCheckIn ?: current.blockDuplicateCheckIn,
            selectedLocationId = requestedLocation?.takeIf { it in result.locationIds },
            completeOnboarding = completeOnboarding
        )
    }
}

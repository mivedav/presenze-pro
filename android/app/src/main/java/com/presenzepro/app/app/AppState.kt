package com.presenzepro.app.app

import android.content.Context
import com.presenzepro.app.domain.ToastStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.UUID

data class AppSettings(
    val businessName: String = "",
    val operatorName: String = "Titolare",
    val onboardingCompleted: Boolean = false,
    val demoDataEnabled: Boolean = false,
    val demoSeedDone: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val leadDays: Int = 7,
    val lowCreditThreshold: Int = 2,
    val blockDuplicateCheckIn: Boolean = true,
    val selectedLocationId: String? = null,
    val hasPin: Boolean = false
) {
    val displayBusinessName: String
        get() = businessName.trim().ifEmpty { AppInfo.NAME }
}

/**
 * Stato delle preferenze dell'app (equivalente di AppState.swift).
 * Le preferenze non sensibili sono salvate in SharedPreferences private;
 * l'hash del PIN è protetto dall'Android Keystore tramite SecureStore.
 */
class StateStore(private val context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("presenze_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private fun load(): AppSettings {
        val storedOperator = prefs.getString(KEY_OPERATOR, "").orEmpty()
        val storedLead = prefs.getInt(KEY_LEAD, 0)
        val storedCredits = prefs.getInt(KEY_CREDITS, 0)
        return AppSettings(
            businessName = prefs.getString(KEY_BUSINESS, "").orEmpty(),
            operatorName = storedOperator.ifEmpty { "Titolare" },
            onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING, false),
            demoDataEnabled = prefs.getBoolean(KEY_DEMO_DATA, false),
            demoSeedDone = prefs.getBoolean(KEY_DEMO_SEED, false),
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK, false),
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, false),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, false),
            leadDays = if (storedLead == 0) 7 else storedLead,
            lowCreditThreshold = if (storedCredits == 0) 2 else storedCredits,
            blockDuplicateCheckIn = if (!prefs.contains(KEY_BLOCK_DUP)) true else prefs.getBoolean(KEY_BLOCK_DUP, true),
            selectedLocationId = prefs.getString(KEY_SELECTED_LOCATION, null),
            hasPin = SecureStore.get(context) != null
        )
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val current = _state.value
        val next = transform(current)
        _state.value = next
        prefs.edit().apply {
            putString(KEY_BUSINESS, next.businessName)
            putString(KEY_OPERATOR, next.operatorName)
            putBoolean(KEY_ONBOARDING, next.onboardingCompleted)
            putBoolean(KEY_DEMO_DATA, next.demoDataEnabled)
            putBoolean(KEY_DEMO_SEED, next.demoSeedDone)
            putBoolean(KEY_APP_LOCK, next.appLockEnabled)
            putBoolean(KEY_BIOMETRIC, next.biometricEnabled)
            putBoolean(KEY_NOTIFICATIONS, next.notificationsEnabled)
            putInt(KEY_LEAD, next.leadDays)
            putInt(KEY_CREDITS, next.lowCreditThreshold)
            putBoolean(KEY_BLOCK_DUP, next.blockDuplicateCheckIn)
            if (next.selectedLocationId != null) putString(KEY_SELECTED_LOCATION, next.selectedLocationId)
            else remove(KEY_SELECTED_LOCATION)
        }.apply()
    }

    fun setBusinessName(value: String) = update { it.copy(businessName = value) }
    fun setOperatorName(value: String) = update { it.copy(operatorName = value.ifBlank { "Titolare" }) }
    fun setOnboardingCompleted(value: Boolean) = update { it.copy(onboardingCompleted = value) }
    fun setDemoDataEnabled(value: Boolean) = update { it.copy(demoDataEnabled = value) }
    fun setDemoSeedDone(value: Boolean) = update { it.copy(demoSeedDone = value) }
    fun setAppLockEnabled(value: Boolean) = update {
        it.copy(appLockEnabled = value, biometricEnabled = if (value) it.biometricEnabled else false)
    }
    fun setBiometricEnabled(value: Boolean) = update { it.copy(biometricEnabled = value) }
    fun setNotificationsEnabled(value: Boolean) = update { it.copy(notificationsEnabled = value) }
    fun setLeadDays(value: Int) = update { it.copy(leadDays = value.coerceIn(1, 30)) }
    fun setLowCreditThreshold(value: Int) = update { it.copy(lowCreditThreshold = value.coerceIn(0, 10)) }
    fun setBlockDuplicateCheckIn(value: Boolean) = update { it.copy(blockDuplicateCheckIn = value) }
    fun setSelectedLocationId(value: String?) = update { it.copy(selectedLocationId = value) }

    fun setPin(pin: String) {
        SecureStore.put(context, hash(pin))
        update { it.copy(hasPin = true) }
    }

    fun removePin() {
        SecureStore.delete(context)
        update { it.copy(hasPin = false, appLockEnabled = false, biometricEnabled = false) }
    }

    fun verifyPin(pin: String): Boolean {
        val stored = SecureStore.get(context) ?: return false
        return stored == hash(pin)
    }

    fun completeOnboarding() = update { it.copy(onboardingCompleted = true) }

    /**
     * Applica le preferenze portabili arrivate da una configurazione importata.
     * Non tocca PIN, blocco app, biometria, permesso notifiche né flag di onboarding,
     * salvo [completeOnboarding] quando l'import viene fatto dal primo avvio.
     */
    fun restoreConfiguration(
        businessName: String,
        operatorName: String,
        leadDays: Int,
        lowCreditThreshold: Int,
        blockDuplicateCheckIn: Boolean,
        selectedLocationId: String?,
        completeOnboarding: Boolean = false
    ) {
        update {
            it.copy(
                businessName = businessName,
                operatorName = operatorName.ifBlank { "Titolare" },
                leadDays = leadDays.coerceIn(1, 30),
                lowCreditThreshold = lowCreditThreshold.coerceIn(0, 10),
                blockDuplicateCheckIn = blockDuplicateCheckIn,
                selectedLocationId = selectedLocationId,
                demoDataEnabled = false,
                demoSeedDone = true,
                onboardingCompleted = it.onboardingCompleted || completeOnboarding
            )
        }
    }

    companion object {
        private const val KEY_BUSINESS = "app.businessName"
        private const val KEY_OPERATOR = "app.operatorName"
        private const val KEY_ONBOARDING = "app.onboardingCompleted"
        private const val KEY_DEMO_DATA = "app.demoDataEnabled"
        private const val KEY_DEMO_SEED = "app.demoSeedDone"
        private const val KEY_APP_LOCK = "app.appLockEnabled"
        private const val KEY_BIOMETRIC = "app.biometricEnabled"
        private const val KEY_NOTIFICATIONS = "app.notificationsEnabled"
        private const val KEY_LEAD = "app.leadDays"
        private const val KEY_CREDITS = "app.lowCreditThreshold"
        private const val KEY_BLOCK_DUP = "app.blockDuplicateCheckIn"
        private const val KEY_SELECTED_LOCATION = "app.selectedLocationID"

        fun hash(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

data class ToastMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val style: ToastStyle
)

class ToastController(private val scope: CoroutineScope) {
    private val _message = MutableStateFlow<ToastMessage?>(null)
    val message: StateFlow<ToastMessage?> = _message.asStateFlow()

    fun show(text: String, style: ToastStyle = ToastStyle.success) {
        val msg = ToastMessage(text = text, style = style)
        _message.value = msg
        scope.launch {
            delay(2600)
            if (_message.value?.id == msg.id) _message.value = null
        }
    }

    fun dismiss() {
        _message.value = null
    }
}

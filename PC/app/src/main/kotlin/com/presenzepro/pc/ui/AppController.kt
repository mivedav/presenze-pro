package com.presenzepro.pc.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.presenzepro.pc.core.AuditActions
import com.presenzepro.pc.core.AuditLog
import com.presenzepro.pc.core.BackupSection
import com.presenzepro.pc.core.ConfigStore
import com.presenzepro.pc.core.DemoData
import com.presenzepro.pc.core.ImportInspection
import com.presenzepro.pc.core.StoreData
import com.presenzepro.pc.core.now
import java.nio.file.Files
import java.nio.file.Path

data class Notice(val text: String, val isError: Boolean)

class AppController(val store: ConfigStore = ConfigStore()) {
    var data by mutableStateOf(store.loadOrEmpty())
        private set

    var notice by mutableStateOf<Notice?>(null)
        private set

    fun showInfo(text: String) { notice = Notice(text, false) }
    fun showError(text: String) { notice = Notice(text, true) }
    fun dismissNotice() { notice = null }

    /** Applica una modifica, salva subito su disco e aggiorna l'interfaccia. */
    fun mutate(successMessage: String? = null, block: (StoreData) -> StoreData): Boolean {
        return try {
            val updated = block(data)
            store.save(updated)
            data = updated
            if (successMessage != null) showInfo(successMessage)
            true
        } catch (e: Exception) {
            showError(e.message ?: "Operazione non riuscita.")
            false
        }
    }

    fun log(action: String, details: String): StoreData {
        val updated = data.copy(
            audits = data.audits + AuditLog(date = now(), actor = data.settings.operatorName, action = action, details = details)
        )
        data = updated
        return updated
    }

    fun exportConfig(sections: Set<BackupSection>, target: Path): Boolean {
        return try {
            store.exportToFile(data, sections, target)
            val updated = data.copy(
                audits = data.audits + AuditLog(
                    date = now(), actor = data.settings.operatorName, action = AuditActions.BACKUP_EXPORT,
                    details = "Configurazione JSON v3 (${sections.size} sezioni) → ${target.fileName}"
                )
            )
            store.save(updated)
            data = updated
            showInfo("Configurazione esportata in ${target.toAbsolutePath()}")
            true
        } catch (e: Exception) {
            showError("Impossibile esportare la configurazione: ${e.message}")
            false
        }
    }

    /** Salva un file esportato (CSV/XLSX/PDF) scelto dall'utente e lo registra nel registro attività. */
    fun saveExport(
        defaultName: String,
        extension: String,
        action: String,
        details: String,
        build: (StoreData) -> ByteArray
    ): Boolean {
        val target = FileDialogs.save(null, "Salva $defaultName", defaultName, extension) ?: return false
        return try {
            Files.write(target, build(data))
            val updated = data.copy(
                audits = data.audits + AuditLog(
                    date = now(), actor = data.settings.operatorName, action = action,
                    details = "$details → ${target.fileName}"
                )
            )
            store.save(updated)
            data = updated
            showInfo("File salvato in ${target.toAbsolutePath()}")
            true
        } catch (e: Exception) {
            showError("Impossibile salvare il file: ${e.message}")
            false
        }
    }

    fun inspectImport(text: String): ImportInspection? {
        return try {
            store.inspectImport(text)
        } catch (e: Exception) {
            showError("File di configurazione non valido: ${e.message}")
            null
        }
    }

    fun applyImport(inspection: ImportInspection): Boolean {
        if (!inspection.canImport) {
            showError("Importazione bloccata: riferimenti mancanti.")
            return false
        }
        return try {
            val result = store.applyImport(inspection)
            val updated = result.data.copy(
                audits = result.data.audits + AuditLog(
                    date = now(), actor = result.data.settings.operatorName, action = AuditActions.BACKUP_IMPORT,
                    details = "Configurazione JSON v${inspection.preview.version} (${inspection.preview.sections.size} sezioni)"
                )
            )
            store.save(updated)
            data = updated
            val backupText = result.backupPath?.let { " Backup automatico: ${Path.of(it).fileName}" } ?: ""
            if (inspection.preview.isPartial) {
                showInfo("Sezioni importate: ${inspection.preview.selectedSectionsText()}. Le altre sezioni non sono state modificate.$backupText")
            } else {
                showInfo("Configurazione importata.$backupText")
            }
            true
        } catch (e: Exception) {
            showError("Importazione non riuscita: ${e.message}")
            false
        }
    }

    fun restoreBackupFile(path: Path, onInspection: (ImportInspection) -> Unit) {
        try {
            val text = Files.readString(path)
            val inspection = inspectImport(text)
            if (inspection != null) onInspection(inspection)
        } catch (e: Exception) {
            showError("Impossibile leggere il backup: ${e.message}")
        }
    }

    /** Crea un archivio locale vuoto (primo avvio "Inizia da zero"). */
    fun initializeEmpty() {
        try {
            if (!Files.exists(store.configFile)) {
                val initial = StoreData()
                store.save(initial)
                data = initial
            }
            showInfo("Configurazione pronta. Crea la prima sede nelle Impostazioni.")
        } catch (e: Exception) {
            showError("Impossibile creare la configurazione: ${e.message}")
        }
    }

    fun loadDemo() {
        try {
            store.backupCurrent()
            val seeded = DemoData.seed()
            val updated = seeded.copy(
                audits = seeded.audits + AuditLog(
                    date = now(), actor = seeded.settings.operatorName, action = AuditActions.DEMO_DATA,
                    details = "Caricati dati dimostrativi"
                )
            )
            store.save(updated)
            data = updated
            showInfo("Dati dimostrativi caricati.")
        } catch (e: Exception) {
            showError("Impossibile caricare i dati dimostrativi: ${e.message}")
        }
    }

    fun clearAll() {
        try {
            store.backupCurrent()
            val cleared = StoreData(
                settings = data.settings.copy(selectedLocationId = null),
                audits = data.audits + AuditLog(
                    date = now(), actor = data.settings.operatorName, action = AuditActions.CLEAR_DATA,
                    details = "Azzerati tutti i dati"
                )
            )
            store.save(cleared)
            data = cleared
            showInfo("Tutti i dati sono stati azzerati. Backup automatico creato.")
        } catch (e: Exception) {
            showError("Impossibile azzerare i dati: ${e.message}")
        }
    }
}

package com.presenzepro.pc.core

import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BackupInfo(
    val path: Path,
    val name: String,
    val sizeBytes: Long,
    val modifiedAt: Long
)

/**
 * Archivio locale nativo del PC: un unico file JSON con lo stesso schema v3 dei telefoni,
 * scritto in modo atomico (file temporaneo + sostituzione) e con backup automatici prima
 * di ogni importazione.
 */
class ConfigStore(
    val directory: Path = defaultDirectory(),
    private val maxBackups: Int = 20
) {
    val configFile: Path get() = directory.resolve("configurazione.json")
    val backupDirectory: Path get() = directory.resolve("backups")

    @Synchronized
    fun load(): StoreData {
        if (!Files.exists(configFile)) return StoreData()
        val text = Files.readString(configFile, StandardCharsets.UTF_8)
        return parseFull(text)
    }

    @Synchronized
    fun loadOrEmpty(): StoreData = try {
        load()
    } catch (e: Exception) {
        StoreData()
    }

    private fun parseFull(text: String): StoreData {
        val inspection = BackupService.inspect(text, StoreData())
        if (!inspection.canImport) {
            throw IllegalArgumentException(BackupService.referenceErrorMessage(inspection.problems))
        }
        val applied = BackupService.apply(StoreData(), inspection)
        // Un file locale è sempre completo: se manca una sezione la consideriamo vuota.
        return applied.copy(
            settings = inspection.imported.settings?.let { s ->
                s.copy(selectedLocationId = s.selectedLocationId?.takeIf { id -> applied.locations.any { it.id == id } })
            } ?: applied.settings
        )
    }

    @Synchronized
    fun save(data: StoreData) {
        Files.createDirectories(directory)
        val bytes = BackupService.exportBytes(data)
        val temp = directory.resolve("configurazione.json.tmp")
        Files.write(temp, bytes)
        try {
            Files.move(temp, configFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(temp, configFile, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** Esamina un file senza modificare nulla; restituisce anteprima, diff e problemi di validazione. */
    @Synchronized
    fun inspectImport(jsonText: String): ImportInspection =
        BackupService.inspect(jsonText, loadOrEmpty())

    /**
     * Applica un'ispezione già confermata dall'utente: crea prima un backup automatico della
     * configurazione corrente, poi salva il nuovo file atomico.
     */
    @Synchronized
    fun applyImport(inspection: ImportInspection, at: Long = now()): ImportResult {
        require(inspection.canImport) { BackupService.referenceErrorMessage(inspection.problems) }
        val backupPath = backupCurrent(at)
        val updated = BackupService.apply(inspection.current, inspection, at)
        save(updated)
        pruneBackups()
        return ImportResult(data = updated, inspection = inspection, backupPath = backupPath?.toString())
    }

    @Synchronized
    fun importText(jsonText: String, at: Long = now()): ImportResult =
        applyImport(inspectImport(jsonText), at)

    /** Scrive un file di configurazione selettivo nella destinazione scelta dall'utente. */
    fun exportToFile(
        data: StoreData,
        sections: Set<BackupSection>,
        target: Path,
        at: Long = now()
    ) {
        val parent = target.toAbsolutePath().parent
        if (parent != null) Files.createDirectories(parent)
        Files.write(target, BackupService.exportBytes(data, sections, at))
    }

    @Synchronized
    fun backupCurrent(at: Long = now()): Path? {
        if (!Files.exists(configFile)) return null
        Files.createDirectories(backupDirectory)
        val stamp = BACKUP_STAMP.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
        var target = backupDirectory.resolve("configurazione-$stamp.json")
        var counter = 1
        while (Files.exists(target)) {
            target = backupDirectory.resolve("configurazione-$stamp-$counter.json")
            counter++
        }
        Files.copy(configFile, target)
        return target
    }

    fun listBackups(): List<BackupInfo> {
        if (!Files.exists(backupDirectory)) return emptyList()
        return try {
            Files.list(backupDirectory).use { stream ->
                stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".json") }
                    .map { path ->
                        BackupInfo(
                            path = path,
                            name = path.fileName.toString(),
                            sizeBytes = Files.size(path),
                            modifiedAt = Files.getLastModifiedTime(path).toMillis()
                        )
                    }
                    .sorted(Comparator.comparingLong<BackupInfo> { it.modifiedAt }.reversed())
                    .toList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun pruneBackups() {
        val backups = listBackups()
        if (backups.size <= maxBackups) return
        backups.drop(maxBackups).forEach { info ->
            try { Files.deleteIfExists(info.path) } catch (_: Exception) {}
        }
    }

    companion object {
        private val BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        const val DATA_DIR_PROPERTY = "presenze.dataDir"
        const val DATA_DIR_ENV = "PRESENZE_DATA_DIR"

        /**
         * Modalità portabile: con il JAR eseguibile i dati stanno in `dati\` accanto al JAR (o nella
         * cartella di lavoro quando si avvia dai sorgenti). Se quella cartella non è scrivibile
         * (es. JAR in Program Files) si usa `%APPDATA%\PresenzePro`.
         * L'app installata con l'MSI/EXE (layout jpackage con cartelle `app\` e `runtime\`) usa
         * sempre `%APPDATA%\PresenzePro`, così i dati restano dell'utente anche in Program Files.
         */
        fun defaultDirectory(): Path = directoryFor(currentJar(), Path.of("").toAbsolutePath())

        fun directoryFor(jarPath: Path?, workingDir: Path): Path {
            overrideDirectory()?.let { return it }
            if (jarPath != null && isInstalledLayout(jarPath)) return roamingDirectory()
            val portable = portableDirectory(jarPath, workingDir)
            if (isUsableDirectory(portable)) return portable
            return roamingDirectory()
        }

        fun portableDirectory(
            jarPath: Path? = currentJar(),
            workingDir: Path = Path.of("").toAbsolutePath()
        ): Path {
            val base = jarPath?.toAbsolutePath()?.parent ?: workingDir.toAbsolutePath()
            return base.resolve("dati")
        }

        /** Riconosce l'installazione nativa creata da jpackage (cartella `app` accanto a `runtime`). */
        fun isInstalledLayout(jarPath: Path): Boolean {
            val appDir = jarPath.toAbsolutePath().parent ?: return false
            if (!appDir.fileName.toString().equals("app", ignoreCase = true)) return false
            return appDir.parent?.let { Files.isDirectory(it.resolve("runtime")) } == true
        }

        private fun overrideDirectory(): Path? =
            System.getProperty(DATA_DIR_PROPERTY)?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
                ?: System.getenv(DATA_DIR_ENV)?.takeIf { it.isNotBlank() }?.let { Path.of(it) }

        private fun isUsableDirectory(directory: Path): Boolean {
            var probe: Path? = directory.toAbsolutePath()
            while (probe != null && !Files.exists(probe)) probe = probe.parent
            return probe != null && Files.isDirectory(probe) && Files.isWritable(probe)
        }

        private fun currentJar(): Path? = try {
            val location = ConfigStore::class.java.protectionDomain?.codeSource?.location
            val path = location?.toURI()?.let { Path.of(it) }
            if (path != null && Files.isRegularFile(path) &&
                path.fileName.toString().endsWith(".jar", ignoreCase = true)
            ) path else null
        } catch (_: Exception) {
            null
        }

        private fun roamingDirectory(): Path {
            val appData = System.getenv("APPDATA")
            val base = if (!appData.isNullOrBlank()) {
                Path.of(appData)
            } else {
                val home = System.getProperty("user.home")
                Path.of(home, "AppData", "Roaming")
            }
            return base.resolve("PresenzePro")
        }
    }
}

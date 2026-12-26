package com.presenzepro.pc.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

enum class BackupSection(val key: String, val label: String, val group: String) {
    SETTINGS("settings", "Impostazioni attività", "Configurazione"),
    LOCATIONS("locations", "Sedi", "Struttura"),
    ROOMS("rooms", "Sale", "Struttura"),
    INSTRUCTORS("instructors", "Istruttori", "Staff"),
    STAFF("staff", "Staff", "Staff"),
    PLANS("plans", "Piani di abbonamento", "Abbonamenti"),
    MEMBERS("members", "Iscritti", "Iscritti"),
    MEMBERSHIPS("memberships", "Abbonamenti", "Abbonamenti"),
    CHECK_INS("checkIns", "Ingressi", "Operatività"),
    PAYMENTS("payments", "Pagamenti", "Operatività"),
    COURSES("courses", "Corsi", "Corsi"),
    SESSIONS("sessions", "Lezioni", "Corsi"),
    BOOKINGS("bookings", "Prenotazioni", "Corsi"),
    AUDITS("audits", "Registro attività", "Registro");

    companion object {
        val ALL: Set<BackupSection> = entries.toSet()
        val BASIC: Set<BackupSection> = setOf(SETTINGS, LOCATIONS, ROOMS, INSTRUCTORS, STAFF, PLANS)
        val MEMBERS_AND_MEMBERSHIPS: Set<BackupSection> = setOf(PLANS, MEMBERS, MEMBERSHIPS)
        val OPERATIONAL: Set<BackupSection> = setOf(
            PLANS, MEMBERS, MEMBERSHIPS, CHECK_INS, PAYMENTS, COURSES, SESSIONS, BOOKINGS
        )

        fun fromKey(key: String): BackupSection? = entries.firstOrNull { it.key == key }
    }
}

/** Dipendenze "consigliate" tra sezioni: usate per proporre l'inclusione automatica in export/import. */
object SectionDependencies {
    private val deps: Map<BackupSection, Set<BackupSection>> = mapOf(
        BackupSection.ROOMS to setOf(BackupSection.LOCATIONS),
        BackupSection.MEMBERS to setOf(BackupSection.LOCATIONS),
        BackupSection.PLANS to setOf(BackupSection.LOCATIONS),
        BackupSection.INSTRUCTORS to setOf(BackupSection.LOCATIONS),
        BackupSection.STAFF to setOf(BackupSection.LOCATIONS),
        BackupSection.MEMBERSHIPS to setOf(BackupSection.MEMBERS, BackupSection.PLANS, BackupSection.LOCATIONS),
        BackupSection.CHECK_INS to setOf(
            BackupSection.MEMBERS, BackupSection.MEMBERSHIPS, BackupSection.LOCATIONS, BackupSection.SESSIONS
        ),
        BackupSection.PAYMENTS to setOf(BackupSection.MEMBERS, BackupSection.MEMBERSHIPS, BackupSection.LOCATIONS),
        BackupSection.COURSES to setOf(
            BackupSection.LOCATIONS, BackupSection.ROOMS, BackupSection.INSTRUCTORS
        ),
        BackupSection.SESSIONS to setOf(
            BackupSection.COURSES, BackupSection.ROOMS, BackupSection.INSTRUCTORS
        ),
        BackupSection.BOOKINGS to setOf(BackupSection.SESSIONS, BackupSection.MEMBERS)
    )

    fun direct(section: BackupSection): Set<BackupSection> = deps[section].orEmpty()

    /** Tutte le sezioni collegate (anche indirettamente) a quelle selezionate e non ancora incluse. */
    fun missingFor(selected: Set<BackupSection>): Set<BackupSection> {
        val required = LinkedHashSet<BackupSection>()
        var frontier = selected.toList()
        while (frontier.isNotEmpty()) {
            val next = ArrayList<BackupSection>()
            frontier.forEach { section ->
                direct(section).forEach { dep ->
                    if (dep !in selected && required.add(dep)) next.add(dep)
                }
            }
            frontier = next
        }
        return required
    }

    fun withDependencies(selected: Set<BackupSection>): Set<BackupSection> =
        BackupSection.entries.filter { it in selected || it in missingFor(selected) }.toSet()
}

data class BackupPreview(
    val version: Int,
    val exportedAt: String?,
    val locations: Int,
    val rooms: Int,
    val members: Int,
    val plans: Int,
    val memberships: Int,
    val checkIns: Int,
    val payments: Int,
    val courses: Int,
    val sessions: Int,
    val bookings: Int,
    val instructors: Int,
    val staff: Int,
    val audits: Int,
    val hasSettings: Boolean,
    val sections: Set<BackupSection> = BackupSection.ALL
) {
    val totalRecords: Int
        get() = locations + rooms + members + plans + memberships + checkIns + payments +
            courses + sessions + bookings + instructors + staff + audits

    val isPartial: Boolean get() = sections != BackupSection.ALL

    fun selectedSectionsText(): String =
        BackupSection.entries.filter { it in sections }.joinToString(", ") { it.label }

    fun summaryText(): String = buildString {
        appendLine(if (isPartial) "La configurazione parziale contiene:" else "La configurazione contiene:")
        if (BackupSection.LOCATIONS in sections || BackupSection.ROOMS in sections) {
            appendLine("- $locations sedi, $rooms sale")
        }
        if (BackupSection.INSTRUCTORS in sections || BackupSection.STAFF in sections) {
            appendLine("- $instructors istruttori, $staff operatori")
        }
        if (BackupSection.MEMBERS in sections || BackupSection.PLANS in sections || BackupSection.MEMBERSHIPS in sections) {
            appendLine("- $members iscritti, $plans piani, $memberships abbonamenti")
        }
        if (BackupSection.CHECK_INS in sections || BackupSection.PAYMENTS in sections ||
            BackupSection.COURSES in sections || BackupSection.SESSIONS in sections
        ) {
            appendLine("- $checkIns ingressi, $payments pagamenti, $courses corsi, $sessions lezioni")
        }
        if (BackupSection.BOOKINGS in sections || BackupSection.AUDITS in sections) {
            appendLine("- $bookings prenotazioni, $audits voci di registro")
        }
        if (BackupSection.SETTINGS in sections) appendLine("- preferenze attività")
        appendLine()
        appendLine("Sezioni incluse: ${selectedSectionsText()}.")
        if (isPartial) {
            append("Importando verranno sostituite solo le sezioni incluse; tutte le altre sezioni del computer restano invariate.")
        } else {
            append("Importando verranno sostituiti tutti i dati presenti su questo computer (prima viene creato un backup automatico).")
        }
    }
}

data class SectionDiff(
    val section: BackupSection,
    val selected: Boolean,
    val currentCount: Int,
    val importedCount: Int,
    val added: Int,
    val removed: Int,
    val changed: Int
) {
    val replaced: Boolean get() = selected

    fun description(): String = when {
        !selected -> "Non inclusa: resta invariata ($currentCount)"
        added == 0 && removed == 0 && changed == 0 -> "Nessuna variazione ($currentCount → $importedCount)"
        else -> "$currentCount → $importedCount (${added} aggiunti, ${removed} rimossi, ${changed} modificati)"
    }
}

data class ImportInspection(
    val preview: BackupPreview,
    val diffs: List<SectionDiff>,
    val problems: List<String>,
    val imported: ParsedBackup,
    val current: StoreData
) {
    val canImport: Boolean get() = problems.isEmpty()
    val replacedDiffs: List<SectionDiff> get() = diffs.filter { it.selected }
    val untouchedDiffs: List<SectionDiff> get() = diffs.filter { !it.selected }
}

data class ImportResult(
    val data: StoreData,
    val inspection: ImportInspection,
    val backupPath: String?
)

data class ParsedBackup(
    val version: Int,
    val sections: Set<BackupSection>,
    val preview: BackupPreview,
    val settings: AppSettings?,
    val locations: List<Location>,
    val rooms: List<Room>,
    val members: List<Member>,
    val plans: List<MembershipPlan>,
    val memberships: List<Membership>,
    val checkIns: List<CheckIn>,
    val payments: List<Payment>,
    val courses: List<Course>,
    val sessions: List<CourseSession>,
    val bookings: List<Booking>,
    val instructors: List<Instructor>,
    val staff: List<StaffUser>,
    val audits: List<AuditLog>
)

/**
 * Codec e logica di importazione/esportazione JSON v3, allineato byte-per-campo al formato
 * delle app iOS/Android. I file v1 e v2 restano importabili come configurazione completa.
 */
object BackupService {

    const val VERSION = 3

    private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }

    // ------------------------------------------------------------------ export

    fun exportJson(
        data: StoreData,
        sections: Set<BackupSection> = BackupSection.ALL,
        exportedAt: Long = now()
    ): String {
        val selected = BackupSection.entries.filter { it in sections }.toSet()
        require(selected.isNotEmpty()) { "Seleziona almeno una sezione da esportare." }

        val root = buildJsonObject {
            put("version", VERSION)
            put("exportedAt", iso(exportedAt))
            put("includedSections", buildJsonArray {
                BackupSection.entries.forEach { if (it in selected) add(JsonPrimitive(it.key)) }
            })

            fun putArray(section: BackupSection, block: () -> List<JsonObject>) {
                if (section in selected) {
                    put(section.key, buildJsonArray { block().forEach { add(it) } })
                }
            }

            putArray(BackupSection.LOCATIONS) { data.locations.map(::locationToJson) }
            putArray(BackupSection.ROOMS) { data.rooms.map(::roomToJson) }
            putArray(BackupSection.MEMBERS) { data.members.map(::memberToJson) }
            putArray(BackupSection.PLANS) { data.plans.map(::planToJson) }
            putArray(BackupSection.MEMBERSHIPS) { data.memberships.map(::membershipToJson) }
            putArray(BackupSection.CHECK_INS) { data.checkIns.map(::checkInToJson) }
            putArray(BackupSection.PAYMENTS) { data.payments.map(::paymentToJson) }
            putArray(BackupSection.COURSES) { data.courses.map(::courseToJson) }
            putArray(BackupSection.SESSIONS) { data.sessions.map(::sessionToJson) }
            putArray(BackupSection.BOOKINGS) { data.bookings.map(::bookingToJson) }
            putArray(BackupSection.INSTRUCTORS) { data.instructors.map(::instructorToJson) }
            putArray(BackupSection.STAFF) { data.staff.map(::staffToJson) }
            putArray(BackupSection.AUDITS) { data.audits.map(::auditToJson) }
            if (BackupSection.SETTINGS in selected) {
                val s = data.settings
                put("settings", buildJsonObject {
                    put("businessName", s.businessName)
                    put("operatorName", s.operatorName)
                    put("leadDays", s.leadDays)
                    put("lowCreditThreshold", s.lowCreditThreshold)
                    put("blockDuplicateCheckIn", s.blockDuplicateCheckIn)
                    put("selectedLocationID", s.selectedLocationId?.let(::JsonPrimitive) ?: JsonNull)
                })
            }
        }
        return json.encodeToString(JsonElement.serializer(), root)
    }

    fun exportBytes(
        data: StoreData,
        sections: Set<BackupSection> = BackupSection.ALL,
        exportedAt: Long = now()
    ): ByteArray = exportJson(data, sections, exportedAt).toByteArray(Charsets.UTF_8)

    // ------------------------------------------------------------------ inspect / apply

    fun inspect(jsonText: String, current: StoreData): ImportInspection {
        val imported = parse(jsonText)
        return inspectParsed(imported, current)
    }

    fun inspect(data: ByteArray, current: StoreData): ImportInspection =
        inspect(String(data, Charsets.UTF_8), current)

    fun apply(current: StoreData, inspection: ImportInspection, at: Long = now()): StoreData {
        require(inspection.canImport) {
            inspection.problems.joinToString(" ")
        }
        val p = inspection.imported
        val s = p.sections
        val locations = if (BackupSection.LOCATIONS in s) p.locations else current.locations
        val effectiveSettings = effectiveSettings(current, p, locations)
        val updated = current.copy(
            settings = effectiveSettings,
            locations = locations,
            rooms = if (BackupSection.ROOMS in s) p.rooms else current.rooms,
            members = if (BackupSection.MEMBERS in s) p.members else current.members,
            plans = if (BackupSection.PLANS in s) p.plans else current.plans,
            memberships = if (BackupSection.MEMBERSHIPS in s) p.memberships else current.memberships,
            checkIns = if (BackupSection.CHECK_INS in s) p.checkIns else current.checkIns,
            payments = if (BackupSection.PAYMENTS in s) p.payments else current.payments,
            courses = if (BackupSection.COURSES in s) p.courses else current.courses,
            sessions = if (BackupSection.SESSIONS in s) p.sessions else current.sessions,
            bookings = if (BackupSection.BOOKINGS in s) p.bookings else current.bookings,
            instructors = if (BackupSection.INSTRUCTORS in s) p.instructors else current.instructors,
            staff = if (BackupSection.STAFF in s) p.staff else current.staff,
            audits = if (BackupSection.AUDITS in s) p.audits else current.audits
        )
        return updated
    }

    fun preview(data: ByteArray): BackupPreview = parse(String(data, Charsets.UTF_8)).preview

    private fun effectiveSettings(current: StoreData, p: ParsedBackup, effectiveLocations: List<Location>): AppSettings {
        if (BackupSection.SETTINGS !in p.sections || p.settings == null) return current.settings
        val imported = p.settings
        return imported.copy(
            selectedLocationId = imported.selectedLocationId?.takeIf { id -> effectiveLocations.any { it.id == id } }
        )
    }

    private fun inspectParsed(imported: ParsedBackup, current: StoreData): ImportInspection {
        val s = imported.sections
        val effectiveLocations = if (BackupSection.LOCATIONS in s) imported.locations else current.locations
        val effective = current.copy(
            settings = effectiveSettings(current, imported, effectiveLocations),
            locations = effectiveLocations,
            rooms = if (BackupSection.ROOMS in s) imported.rooms else current.rooms,
            members = if (BackupSection.MEMBERS in s) imported.members else current.members,
            plans = if (BackupSection.PLANS in s) imported.plans else current.plans,
            memberships = if (BackupSection.MEMBERSHIPS in s) imported.memberships else current.memberships,
            checkIns = if (BackupSection.CHECK_INS in s) imported.checkIns else current.checkIns,
            payments = if (BackupSection.PAYMENTS in s) imported.payments else current.payments,
            courses = if (BackupSection.COURSES in s) imported.courses else current.courses,
            sessions = if (BackupSection.SESSIONS in s) imported.sessions else current.sessions,
            bookings = if (BackupSection.BOOKINGS in s) imported.bookings else current.bookings,
            instructors = if (BackupSection.INSTRUCTORS in s) imported.instructors else current.instructors,
            staff = if (BackupSection.STAFF in s) imported.staff else current.staff,
            audits = if (BackupSection.AUDITS in s) imported.audits else current.audits
        )
        val problems = validateReferences(effective)
        val diffs = BackupSection.entries.map { section ->
            val oldItems = current.itemsFor(section)
            val newItems = imported.itemsFor(section)
            val oldById = oldItems.associateBy { it.first }
            val newById = newItems.associateBy { it.first }
            val added = newById.keys.count { it !in oldById }
            val removed = oldById.keys.count { it !in newById }
            val changed = newById.keys.count { id -> oldById[id]?.second != null && oldById[id]?.second != newById[id]?.second }
            SectionDiff(
                section = section,
                selected = section in s,
                currentCount = oldItems.size,
                importedCount = if (section in s) newItems.size else oldItems.size,
                added = if (section in s) added else 0,
                removed = if (section in s) removed else 0,
                changed = if (section in s) changed else 0
            )
        }
        return ImportInspection(
            preview = imported.preview,
            diffs = diffs,
            problems = problems,
            imported = imported,
            current = current
        )
    }

    private fun StoreData.itemsFor(section: BackupSection): List<Pair<String, Any?>> = when (section) {
        BackupSection.SETTINGS -> listOf("settings" to settings)
        BackupSection.LOCATIONS -> locations.map { it.id to it }
        BackupSection.ROOMS -> rooms.map { it.id to it }
        BackupSection.INSTRUCTORS -> instructors.map { it.id to it }
        BackupSection.STAFF -> staff.map { it.id to it }
        BackupSection.PLANS -> plans.map { it.id to it }
        BackupSection.MEMBERS -> members.map { it.id to it }
        BackupSection.MEMBERSHIPS -> memberships.map { it.id to it }
        BackupSection.CHECK_INS -> checkIns.map { it.id to it }
        BackupSection.PAYMENTS -> payments.map { it.id to it }
        BackupSection.COURSES -> courses.map { it.id to it }
        BackupSection.SESSIONS -> sessions.map { it.id to it }
        BackupSection.BOOKINGS -> bookings.map { it.id to it }
        BackupSection.AUDITS -> audits.map { it.id to it }
    }

    private fun ParsedBackup.itemsFor(section: BackupSection): List<Pair<String, Any?>> = when (section) {
        BackupSection.SETTINGS -> listOf("settings" to settings)
        BackupSection.LOCATIONS -> locations.map { it.id to it }
        BackupSection.ROOMS -> rooms.map { it.id to it }
        BackupSection.INSTRUCTORS -> instructors.map { it.id to it }
        BackupSection.STAFF -> staff.map { it.id to it }
        BackupSection.PLANS -> plans.map { it.id to it }
        BackupSection.MEMBERS -> members.map { it.id to it }
        BackupSection.MEMBERSHIPS -> memberships.map { it.id to it }
        BackupSection.CHECK_INS -> checkIns.map { it.id to it }
        BackupSection.PAYMENTS -> payments.map { it.id to it }
        BackupSection.COURSES -> courses.map { it.id to it }
        BackupSection.SESSIONS -> sessions.map { it.id to it }
        BackupSection.BOOKINGS -> bookings.map { it.id to it }
        BackupSection.AUDITS -> audits.map { it.id to it }
    }

    fun validateReferences(data: StoreData): List<String> {
        val locationIds = data.locations.map { it.id }.toSet()
        val roomIds = data.rooms.map { it.id }.toSet()
        val memberIds = data.members.map { it.id }.toSet()
        val planIds = data.plans.map { it.id }.toSet()
        val membershipIds = data.memberships.map { it.id }.toSet()
        val courseIds = data.courses.map { it.id }.toSet()
        val sessionIds = data.sessions.map { it.id }.toSet()
        val instructorIds = data.instructors.map { it.id }.toSet()
        val problems = LinkedHashSet<String>()

        fun requireRef(id: String?, valid: Set<String>, message: String) {
            if (id != null && id !in valid) problems.add(message)
        }

        data.rooms.forEach { room ->
            requireRef(room.locationId, locationIds, "Sala '${room.name}': sede mancante")
        }
        data.members.forEach { member ->
            if (member.allowedLocationIDs.any { it !in locationIds }) {
                problems.add("Iscritto '${member.fullName}': sede consentita mancante")
            }
        }
        data.plans.forEach { plan ->
            if (plan.allowedLocationIDs.any { it !in locationIds }) {
                problems.add("Piano '${plan.name}': sede consentita mancante")
            }
        }
        data.memberships.forEach { m ->
            requireRef(m.memberId, memberIds, "Abbonamento ${m.id}: iscritto mancante")
            requireRef(m.planId, planIds, "Abbonamento ${m.id}: piano mancante")
            requireRef(m.purchasedAtLocationId, locationIds, "Abbonamento ${m.id}: sede di acquisto mancante")
        }
        data.checkIns.forEach { c ->
            requireRef(c.memberId, memberIds, "Ingresso ${c.id}: iscritto mancante")
            requireRef(c.membershipId, membershipIds, "Ingresso ${c.id}: abbonamento mancante")
            requireRef(c.locationId, locationIds, "Ingresso ${c.id}: sede mancante")
            requireRef(c.courseSessionId, sessionIds, "Ingresso ${c.id}: lezione mancante")
        }
        data.payments.forEach { p ->
            requireRef(p.memberId, memberIds, "Pagamento ${p.id}: iscritto mancante")
            requireRef(p.membershipId, membershipIds, "Pagamento ${p.id}: abbonamento mancante")
            requireRef(p.locationId, locationIds, "Pagamento ${p.id}: sede mancante")
        }
        data.courses.forEach { c ->
            requireRef(c.locationId, locationIds, "Corso '${c.name}': sede mancante")
            requireRef(c.roomId, roomIds, "Corso '${c.name}': sala mancante")
            requireRef(c.instructorId, instructorIds, "Corso '${c.name}': istruttore mancante")
        }
        data.sessions.forEach { s ->
            requireRef(s.courseId, courseIds, "Lezione ${s.id}: corso mancante")
            requireRef(s.roomId, roomIds, "Lezione ${s.id}: sala mancante")
            requireRef(s.instructorId, instructorIds, "Lezione ${s.id}: istruttore mancante")
        }
        data.bookings.forEach { b ->
            requireRef(b.sessionId, sessionIds, "Prenotazione ${b.id}: lezione mancante")
            requireRef(b.memberId, memberIds, "Prenotazione ${b.id}: iscritto mancante")
        }
        data.instructors.forEach { i ->
            if (i.locationIDs.any { it !in locationIds }) {
                problems.add("Istruttore '${i.fullName}': sede mancante")
            }
        }
        data.staff.forEach { u ->
            requireRef(u.locationId, locationIds, "Operatore '${u.name}': sede mancante")
        }
        return problems.toList()
    }

    fun referenceErrorMessage(problems: List<String>): String {
        val shown = problems.take(6).joinToString("; ")
        val more = if (problems.size > 6) " e altri ${problems.size - 6} riferimenti mancanti" else ""
        return "Impossibile importare: riferimenti mancanti o sezioni collegate non incluse ($shown$more). " +
            "Includi anche i dati collegati oppure importa su un dispositivo che li contiene già."
    }

    // ------------------------------------------------------------------ parse

    private fun parse(text: String): ParsedBackup {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
                ?: throw IllegalArgumentException("Il file non contiene un oggetto di configurazione.")
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("File JSON non valido: ${e.message ?: "formato non riconosciuto"}")
        }
        val version = root.optInt("version", 1)
        require(version in 1..VERSION) {
            if (version > VERSION) {
                "File creato da una versione più recente dell'app (versione $version)."
            } else {
                "Versione della configurazione non supportata ($version)."
            }
        }

        val sections: Set<BackupSection> = if (version >= 3) {
            val array = root["includedSections"] as? JsonArray
                ?: throw IllegalArgumentException("File di configurazione incompleto: manca l'elenco delle sezioni incluse.")
            val parsed = LinkedHashSet<BackupSection>()
            array.forEach { el ->
                val key = el.stringOrNull() ?: ""
                val section = BackupSection.fromKey(key)
                    ?: throw IllegalArgumentException("Sezione di configurazione sconosciuta: $key")
                parsed.add(section)
            }
            require(parsed.isNotEmpty()) { "Il file non contiene sezioni da importare." }
            parsed
        } else {
            BackupSection.ALL
        }

        fun <T> sectionArray(section: BackupSection, transform: (JsonObject) -> T): List<T> {
            if (section !in sections) return emptyList()
            val arr = root[section.key] as? JsonArray ?: return emptyList()
            return arr.mapIndexed { index, el ->
                val obj = el as? JsonObject
                    ?: throw IllegalArgumentException("${section.label}: voce ${index + 1} non valida.")
                transform(obj)
            }
        }

        val locations = sectionArray(BackupSection.LOCATIONS, ::locationFromJson)
        val rooms = sectionArray(BackupSection.ROOMS, ::roomFromJson)
        val members = sectionArray(BackupSection.MEMBERS, ::memberFromJson)
        val plans = sectionArray(BackupSection.PLANS, ::planFromJson)
        val memberships = sectionArray(BackupSection.MEMBERSHIPS, ::membershipFromJson)
        val checkIns = sectionArray(BackupSection.CHECK_INS, ::checkInFromJson)
        val payments = sectionArray(BackupSection.PAYMENTS, ::paymentFromJson)
        val courses = sectionArray(BackupSection.COURSES, ::courseFromJson)
        val sessions = sectionArray(BackupSection.SESSIONS, ::sessionFromJson)
        val bookings = sectionArray(BackupSection.BOOKINGS, ::bookingFromJson)
        val instructors = sectionArray(BackupSection.INSTRUCTORS, ::instructorFromJson)
        val staff = sectionArray(BackupSection.STAFF, ::staffFromJson)
        val audits = sectionArray(BackupSection.AUDITS, ::auditFromJson)

        val settings = if (BackupSection.SETTINGS in sections) {
            (root["settings"] as? JsonObject)?.let { raw ->
                AppSettings(
                    businessName = raw.optString("businessName", ""),
                    operatorName = raw.optString("operatorName", "").ifBlank { "Titolare" },
                    leadDays = raw.optInt("leadDays", 7).coerceIn(1, 30),
                    lowCreditThreshold = raw.optInt("lowCreditThreshold", 2).coerceIn(0, 10),
                    blockDuplicateCheckIn = raw.optBool("blockDuplicateCheckIn", true),
                    selectedLocationId = raw.idOrNull("selectedLocationID")
                )
            }
        } else null

        val preview = BackupPreview(
            version = version,
            exportedAt = root.optStringOrNull("exportedAt"),
            locations = locations.size,
            rooms = rooms.size,
            members = members.size,
            plans = plans.size,
            memberships = memberships.size,
            checkIns = checkIns.size,
            payments = payments.size,
            courses = courses.size,
            sessions = sessions.size,
            bookings = bookings.size,
            instructors = instructors.size,
            staff = staff.size,
            audits = audits.size,
            hasSettings = settings != null,
            sections = sections
        )
        return ParsedBackup(
            version = version,
            sections = sections,
            preview = preview,
            settings = settings,
            locations = locations,
            rooms = rooms,
            members = members,
            plans = plans,
            memberships = memberships,
            checkIns = checkIns,
            payments = payments,
            courses = courses,
            sessions = sessions,
            bookings = bookings,
            instructors = instructors,
            staff = staff,
            audits = audits
        )
    }

    // ---------------------------------------------------------- JSON <-> models

    private fun iso(millis: Long): String =
        Instant.ofEpochMilli(millis).truncatedTo(ChronoUnit.SECONDS).toString()

    private fun isoOpt(millis: Long?): JsonElement = millis?.let { JsonPrimitive(iso(it)) } ?: JsonNull

    private fun parseIso(value: String): Long = try {
        Instant.parse(value).toEpochMilli()
    } catch (e: Exception) {
        try {
            OffsetDateTime.parse(value).toInstant().toEpochMilli()
        } catch (e2: Exception) {
            throw IllegalArgumentException("Data/ora non valida nella configurazione: $value")
        }
    }

    private fun JsonObject.requiredIso(key: String, context: String): Long {
        val value = optStringOrNull(key) ?: throw IllegalArgumentException("$context: manca $key")
        return parseIso(value)
    }

    private fun JsonObject.optionalIso(key: String): Long? = optStringOrNull(key)?.let(::parseIso)

    private fun JsonObject.idOrNull(key: String): String? =
        optStringOrNull(key)?.ifEmpty { null }

    private fun JsonObject.optString(key: String, default: String): String =
        optStringOrNull(key) ?: default

    private fun JsonObject.optStringOrNull(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return el.stringOrNull()
    }

    private fun JsonObject.optInt(key: String, default: Int): Int {
        val el = this[key] ?: return default
        if (el is JsonNull) return default
        val p = el as? JsonPrimitive ?: return default
        return p.intOrNull ?: p.doubleOrNull?.toInt() ?: default
    }

    private fun JsonObject.optIntOrNull(key: String): Int? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        val p = el as? JsonPrimitive ?: return null
        return p.intOrNull ?: p.doubleOrNull?.toInt()
    }

    private fun JsonObject.optDouble(key: String, default: Double): Double {
        val el = this[key] ?: return default
        if (el is JsonNull) return default
        val p = el as? JsonPrimitive ?: return default
        return p.doubleOrNull ?: p.contentOrNull?.toDoubleOrNull() ?: default
    }

    private fun JsonObject.optBool(key: String, default: Boolean): Boolean {
        val el = this[key] ?: return default
        if (el is JsonNull) return default
        val p = el as? JsonPrimitive ?: return default
        return when (p.contentOrNull?.lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> default
        }
    }

    private fun JsonObject.optStringList(key: String): List<String> {
        val arr = this[key] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { it.stringOrNull()?.ifEmpty { null } }
    }

    private fun JsonElement.stringOrNull(): String? {
        if (this is JsonNull) return null
        val p = this as? JsonPrimitive ?: return null
        return p.contentOrNull
    }

    private fun JsonObject.requireString(key: String, context: String): String =
        optStringOrNull(key) ?: throw IllegalArgumentException("$context: manca $key")

    private fun locationToJson(e: Location): JsonObject = buildJsonObject {
        put("id", e.id); put("name", e.name); put("address", e.address); put("city", e.city)
        put("postalCode", e.postalCode); put("phone", e.phone); put("email", e.email)
        put("colorHex", e.colorHex); put("openingHours", e.openingHours)
        put("singleEntryPrice", e.singleEntryPrice); put("isActive", e.isActive)
        put("createdAt", iso(e.createdAt))
    }

    private fun locationFromJson(o: JsonObject) = Location(
        id = o.requireString("id", "Sede"), name = o.requireString("name", "Sede"),
        address = o.optString("address", ""), city = o.optString("city", ""),
        postalCode = o.optString("postalCode", ""), phone = o.optString("phone", ""),
        email = o.optString("email", ""), colorHex = o.optString("colorHex", "#0E7C6B"),
        openingHours = o.optString("openingHours", ""),
        singleEntryPrice = o.optDouble("singleEntryPrice", 10.0),
        isActive = o.optBool("isActive", true),
        createdAt = o.requiredIso("createdAt", "Sede")
    )

    private fun roomToJson(e: Room): JsonObject = buildJsonObject {
        put("id", e.id); put("name", e.name); put("capacity", e.capacity)
        put("locationID", e.locationId?.let(::JsonPrimitive) ?: JsonNull)
    }

    private fun roomFromJson(o: JsonObject) = Room(
        id = o.requireString("id", "Sala"), name = o.requireString("name", "Sala"),
        capacity = o.optInt("capacity", 12), locationId = o.idOrNull("locationID")
    )

    private fun memberToJson(e: Member): JsonObject = buildJsonObject {
        put("id", e.id); put("firstName", e.firstName); put("lastName", e.lastName)
        put("phone", e.phone); put("email", e.email); put("birthDate", isoOpt(e.birthDate))
        put("taxCode", e.taxCode); put("cardCode", e.cardCode)
        put("photoData", e.photoDataBase64?.let(::JsonPrimitive) ?: JsonNull)
        put("isActive", e.isActive)
        put("allowedLocationIDs", buildJsonArray { e.allowedLocationIDs.forEach { add(JsonPrimitive(it)) } })
        put("gdprConsent", e.gdprConsent); put("marketingConsent", e.marketingConsent)
        put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun memberFromJson(o: JsonObject) = Member(
        id = o.requireString("id", "Iscritto"),
        firstName = o.requireString("firstName", "Iscritto"),
        lastName = o.requireString("lastName", "Iscritto"),
        phone = o.optString("phone", ""), email = o.optString("email", ""),
        birthDate = o.optionalIso("birthDate"), taxCode = o.optString("taxCode", ""),
        cardCode = o.optString("cardCode", ""), photoDataBase64 = o.optStringOrNull("photoData"),
        isActive = o.optBool("isActive", true),
        allowedLocationIDs = o.optStringList("allowedLocationIDs"),
        gdprConsent = o.optBool("gdprConsent", false),
        marketingConsent = o.optBool("marketingConsent", false),
        notes = o.optString("notes", ""), createdAt = o.requiredIso("createdAt", "Iscritto")
    )

    private fun planToJson(e: MembershipPlan): JsonObject = buildJsonObject {
        put("id", e.id); put("name", e.name); put("type", e.type.name); put("price", e.price)
        put("credits", e.credits); put("durationDays", e.durationDays)
        put("validityDays", e.validityDays); put("graceDays", e.graceDays)
        put("maxFreezes", e.maxFreezes)
        put("allowedLocationIDs", buildJsonArray { e.allowedLocationIDs.forEach { add(JsonPrimitive(it)) } })
        put("colorHex", e.colorHex); put("notes", e.notes); put("isActive", e.isActive)
        put("createdAt", iso(e.createdAt))
    }

    private fun planFromJson(o: JsonObject) = MembershipPlan(
        id = o.requireString("id", "Piano"), name = o.requireString("name", "Piano"),
        type = enumValue<PlanType>(o.optString("type", "credits"), "Piano"),
        price = o.optDouble("price", 0.0), credits = o.optInt("credits", 0),
        durationDays = o.optInt("durationDays", 30), validityDays = o.optInt("validityDays", 0),
        graceDays = o.optInt("graceDays", 0), maxFreezes = o.optInt("maxFreezes", 1),
        allowedLocationIDs = o.optStringList("allowedLocationIDs"),
        colorHex = o.optString("colorHex", "#0E7C6B"), notes = o.optString("notes", ""),
        isActive = o.optBool("isActive", true), createdAt = o.requiredIso("createdAt", "Piano")
    )

    private fun membershipToJson(e: Membership): JsonObject = buildJsonObject {
        put("id", e.id)
        put("memberID", e.memberId?.let(::JsonPrimitive) ?: JsonNull)
        put("planID", e.planId?.let(::JsonPrimitive) ?: JsonNull)
        put("startDate", iso(e.startDate)); put("endDate", isoOpt(e.endDate))
        put("creditsRemaining", e.creditsRemaining); put("pricePaid", e.pricePaid)
        put("purchasedAtLocationID", e.purchasedAtLocationId?.let(::JsonPrimitive) ?: JsonNull)
        put("isSuspended", e.isSuspended); put("suspendedAt", isoOpt(e.suspendedAt))
        put("freezeCount", e.freezeCount); put("isCancelled", e.isCancelled)
        put("graceDays", e.graceDays); put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun membershipFromJson(o: JsonObject) = Membership(
        id = o.requireString("id", "Abbonamento"), memberId = o.idOrNull("memberID"),
        planId = o.idOrNull("planID"), startDate = o.requiredIso("startDate", "Abbonamento"),
        endDate = o.optionalIso("endDate"), creditsRemaining = o.optInt("creditsRemaining", 0),
        pricePaid = o.optDouble("pricePaid", 0.0),
        purchasedAtLocationId = o.idOrNull("purchasedAtLocationID"),
        isSuspended = o.optBool("isSuspended", false), suspendedAt = o.optionalIso("suspendedAt"),
        freezeCount = o.optInt("freezeCount", 0), isCancelled = o.optBool("isCancelled", false),
        graceDays = o.optInt("graceDays", 0), notes = o.optString("notes", ""),
        createdAt = o.requiredIso("createdAt", "Abbonamento")
    )

    private fun checkInToJson(e: CheckIn): JsonObject = buildJsonObject {
        put("id", e.id); put("date", iso(e.date)); put("kind", e.kind.name)
        put("memberID", e.memberId?.let(::JsonPrimitive) ?: JsonNull)
        put("membershipID", e.membershipId?.let(::JsonPrimitive) ?: JsonNull)
        put("locationID", e.locationId?.let(::JsonPrimitive) ?: JsonNull)
        put("amountPaid", e.amountPaid); put("operatorName", e.operatorName); put("note", e.note)
        put("courseSessionID", e.courseSessionId?.let(::JsonPrimitive) ?: JsonNull)
    }

    private fun checkInFromJson(o: JsonObject) = CheckIn(
        id = o.requireString("id", "Ingresso"), date = o.requiredIso("date", "Ingresso"),
        kind = enumValue<CheckInKind>(o.optString("kind", "membership"), "Ingresso"),
        memberId = o.idOrNull("memberID"), membershipId = o.idOrNull("membershipID"),
        locationId = o.idOrNull("locationID"), amountPaid = o.optDouble("amountPaid", 0.0),
        operatorName = o.optString("operatorName", ""), note = o.optString("note", ""),
        courseSessionId = o.idOrNull("courseSessionID")
    )

    private fun paymentToJson(e: Payment): JsonObject = buildJsonObject {
        put("id", e.id); put("date", iso(e.date)); put("amount", e.amount); put("method", e.method.name)
        put("memberID", e.memberId?.let(::JsonPrimitive) ?: JsonNull)
        put("membershipID", e.membershipId?.let(::JsonPrimitive) ?: JsonNull)
        put("locationID", e.locationId?.let(::JsonPrimitive) ?: JsonNull)
        put("receiptNumber", e.receiptNumber); put("kind", e.kind); put("note", e.note)
    }

    private fun paymentFromJson(o: JsonObject) = Payment(
        id = o.requireString("id", "Pagamento"), date = o.requiredIso("date", "Pagamento"),
        amount = o.optDouble("amount", 0.0),
        method = enumValue<PaymentMethod>(o.optString("method", "cash"), "Pagamento"),
        memberId = o.idOrNull("memberID"), membershipId = o.idOrNull("membershipID"),
        locationId = o.idOrNull("locationID"), receiptNumber = o.optString("receiptNumber", ""),
        kind = o.optString("kind", "membership"), note = o.optString("note", "")
    )

    private fun courseToJson(e: Course): JsonObject = buildJsonObject {
        put("id", e.id); put("name", e.name); put("details", e.details); put("colorHex", e.colorHex)
        put("locationID", e.locationId?.let(::JsonPrimitive) ?: JsonNull)
        put("roomID", e.roomId?.let(::JsonPrimitive) ?: JsonNull)
        put("instructorID", e.instructorId?.let(::JsonPrimitive) ?: JsonNull)
        put("capacity", e.capacity); put("durationMinutes", e.durationMinutes)
        put("weekday", e.weekday); put("startHour", e.startHour); put("startMinute", e.startMinute)
        put("isActive", e.isActive); put("createdAt", iso(e.createdAt))
    }

    private fun courseFromJson(o: JsonObject) = Course(
        id = o.requireString("id", "Corso"), name = o.requireString("name", "Corso"),
        details = o.optString("details", ""), colorHex = o.optString("colorHex", "#2563EB"),
        locationId = o.idOrNull("locationID"), roomId = o.idOrNull("roomID"),
        instructorId = o.idOrNull("instructorID"), capacity = o.optInt("capacity", 12),
        durationMinutes = o.optInt("durationMinutes", 60), weekday = o.optInt("weekday", 2),
        startHour = o.optInt("startHour", 18), startMinute = o.optInt("startMinute", 0),
        isActive = o.optBool("isActive", true), createdAt = o.requiredIso("createdAt", "Corso")
    )

    private fun sessionToJson(e: CourseSession): JsonObject = buildJsonObject {
        put("id", e.id); put("startDate", iso(e.startDate)); put("endDate", iso(e.endDate))
        put("courseID", e.courseId?.let(::JsonPrimitive) ?: JsonNull)
        put("roomID", e.roomId?.let(::JsonPrimitive) ?: JsonNull)
        put("instructorID", e.instructorId?.let(::JsonPrimitive) ?: JsonNull)
        put("capacityOverride", e.capacityOverride?.let(::JsonPrimitive) ?: JsonNull)
        put("isCancelled", e.isCancelled); put("notes", e.notes)
    }

    private fun sessionFromJson(o: JsonObject) = CourseSession(
        id = o.requireString("id", "Lezione"), startDate = o.requiredIso("startDate", "Lezione"),
        endDate = o.requiredIso("endDate", "Lezione"), courseId = o.idOrNull("courseID"),
        roomId = o.idOrNull("roomID"), instructorId = o.idOrNull("instructorID"),
        capacityOverride = o.optIntOrNull("capacityOverride"),
        isCancelled = o.optBool("isCancelled", false), notes = o.optString("notes", "")
    )

    private fun bookingToJson(e: Booking): JsonObject = buildJsonObject {
        put("id", e.id); put("createdAt", iso(e.createdAt)); put("status", e.status.name)
        put("sessionID", e.sessionId?.let(::JsonPrimitive) ?: JsonNull)
        put("memberID", e.memberId?.let(::JsonPrimitive) ?: JsonNull)
        put("note", e.note)
    }

    private fun bookingFromJson(o: JsonObject) = Booking(
        id = o.requireString("id", "Prenotazione"), createdAt = o.requiredIso("createdAt", "Prenotazione"),
        status = enumValue<BookingStatus>(o.optString("status", "confirmed"), "Prenotazione"),
        sessionId = o.idOrNull("sessionID"), memberId = o.idOrNull("memberID"),
        note = o.optString("note", "")
    )

    private fun instructorToJson(e: Instructor): JsonObject = buildJsonObject {
        put("id", e.id); put("firstName", e.firstName); put("lastName", e.lastName)
        put("phone", e.phone); put("email", e.email); put("colorHex", e.colorHex)
        put("locationIDs", buildJsonArray { e.locationIDs.forEach { add(JsonPrimitive(it)) } })
        put("isActive", e.isActive); put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun instructorFromJson(o: JsonObject) = Instructor(
        id = o.requireString("id", "Istruttore"),
        firstName = o.requireString("firstName", "Istruttore"),
        lastName = o.requireString("lastName", "Istruttore"),
        phone = o.optString("phone", ""), email = o.optString("email", ""),
        colorHex = o.optString("colorHex", "#2563EB"),
        locationIDs = o.optStringList("locationIDs"), isActive = o.optBool("isActive", true),
        notes = o.optString("notes", ""), createdAt = o.requiredIso("createdAt", "Istruttore")
    )

    private fun staffToJson(e: StaffUser): JsonObject = buildJsonObject {
        put("id", e.id); put("name", e.name); put("role", e.role.name)
        put("locationID", e.locationId?.let(::JsonPrimitive) ?: JsonNull)
        put("isActive", e.isActive); put("createdAt", iso(e.createdAt))
    }

    private fun staffFromJson(o: JsonObject) = StaffUser(
        id = o.requireString("id", "Operatore"), name = o.requireString("name", "Operatore"),
        role = enumValue<StaffRole>(o.optString("role", "receptionist"), "Operatore"),
        locationId = o.idOrNull("locationID"), isActive = o.optBool("isActive", true),
        createdAt = o.requiredIso("createdAt", "Operatore")
    )

    private fun auditToJson(e: AuditLog): JsonObject = buildJsonObject {
        put("id", e.id); put("date", iso(e.date)); put("actor", e.actor)
        put("action", e.action); put("details", e.details)
    }

    private fun auditFromJson(o: JsonObject) = AuditLog(
        id = o.requireString("id", "Registro"), date = o.requiredIso("date", "Registro"),
        actor = o.optString("actor", ""), action = o.optString("action", ""),
        details = o.optString("details", "")
    )

    private inline fun <reified T : Enum<T>> enumValue(raw: String, context: String): T =
        enumValues<T>().firstOrNull { it.name == raw }
            ?: throw IllegalArgumentException("$context: valore '$raw' non riconosciuto.")
}

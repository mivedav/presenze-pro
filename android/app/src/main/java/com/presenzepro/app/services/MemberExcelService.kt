package com.presenzepro.app.services

import com.presenzepro.app.core.DAY_MILLIS
import com.presenzepro.app.core.addDaysKeepingTime
import com.presenzepro.app.core.daysBetween
import com.presenzepro.app.core.now
import com.presenzepro.app.core.Fmt

import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.core.toEpochMillis
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppData
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.daysRemaining
import com.presenzepro.app.domain.isUsable
import com.presenzepro.app.domain.kindDescription
import com.presenzepro.app.domain.status
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

data class MemberImportResult(
    val createdMembers: Int,
    val updatedMembers: Int,
    val createdMemberships: Int,
    val updatedMemberships: Int,
    val createdPlans: Int
) {
    val summary: String
        get() = buildString {
            append("Iscritti: ${createdMembers + updatedMembers} elaborati ($createdMembers nuovi, $updatedMembers aggiornati)")
            if (createdMemberships + updatedMemberships > 0) {
                append(" · abbonamenti: $createdMemberships nuovi, $updatedMemberships aggiornati")
            }
            if (createdPlans > 0) append(" · $createdPlans piani creati")
        }
}

class MemberImportException(val errors: List<String>) :
    Exception(errors.take(8).joinToString("\n") + if (errors.size > 8) "\n… e altri ${errors.size - 8} errori." else "")

/**
 * Export/import Excel dell'elenco iscritti con tutti i dettagli:
 * anagrafica, sedi, consensi, abbonamento attivo, scadenze, accessi e pagamenti.
 * L'import legge il foglio "Iscritti", valida tutto prima di scrivere e aggiorna/crea
 * iscritti, abbonamenti attivi e piani mancanti.
 */
object MemberExcelService {

    const val SHEET_MEMBERS = "Iscritti"
    const val SHEET_MEMBERSHIPS = "Abbonamenti"
    const val SHEET_CHECKINS = "Accessi"
    const val SHEET_PAYMENTS = "Pagamenti"

    val MEMBER_HEADERS = listOf(
        "Nome", "Cognome", "Telefono", "Email", "Data di nascita", "Codice fiscale", "Codice tessera",
        "Stato iscritto", "Sedi abilitate", "Consenso privacy", "Consenso marketing", "Data iscrizione", "Note",
        "Abbonamento attivo", "Stato abbonamento", "Tipo piano", "Crediti residui", "Crediti inclusi",
        "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Giorni residui", "Prezzo abbonamento attivo",
        "Abbonamenti attivi", "Abbonamenti totali", "Accessi totali", "Accessi ultimi 30 giorni",
        "Ultimo accesso", "Totale pagato"
    )

    private val MEMBERSHIP_HEADERS = listOf(
        "Codice tessera", "Nome", "Cognome", "Piano", "Tipo piano", "Stato", "Crediti residui", "Crediti inclusi",
        "Data inizio", "Data scadenza", "Giorni residui", "Prezzo pagato", "Sede acquisto", "Sospeso",
        "Data sospensione", "Congelamenti", "Annullato", "Giorni tolleranza", "Note", "Creato il"
    )

    private val CHECKIN_HEADERS = listOf(
        "Data e ora", "Codice tessera", "Nome", "Cognome", "Tipo ingresso", "Sede", "Importo", "Operatore", "Note"
    )

    private val PAYMENT_HEADERS = listOf(
        "Data e ora", "Codice tessera", "Nome", "Cognome", "Importo", "Metodo", "Tipo", "Sede", "Ricevuta", "Note"
    )

    private val dateFormats = listOf(
        Regex("\\d{4}-\\d{2}-\\d{2}") to DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT),
        Regex("\\d{1,2}/\\d{1,2}/\\d{4}") to DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT),
        Regex("\\d{1,2}-\\d{1,2}-\\d{4}") to DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT),
        Regex("\\d{1,2}/\\d{1,2}/\\d{2}") to DateTimeFormatter.ofPattern("d/M/uu").withResolverStyle(ResolverStyle.STRICT)
    )

    suspend fun export(dao: AppDao, at: Long = now()): ByteArray {
        val data = AppData(
            locations = dao.locations(),
            rooms = dao.rooms(),
            members = dao.members(),
            plans = dao.plans(),
            memberships = dao.memberships(),
            checkIns = dao.checkIns(),
            payments = dao.payments(),
            courses = dao.courses(),
            sessions = dao.sessions(),
            bookings = dao.bookings(),
            instructors = dao.instructors(),
            staff = dao.staff(),
            audits = dao.audits()
        )
        return export(data, at)
    }

    fun export(data: AppData, at: Long = now()): ByteArray {
        val sortedMembers = data.members.sortedWith(compareBy({ it.lastName.lowercase() }, { it.firstName.lowercase() }))

        val memberRows = mutableListOf<List<XlsxCell>>()
        memberRows.add(MEMBER_HEADERS.map { XlsxCell.Text(it) })
        for (member in sortedMembers) {
            val locationNames = member.allowedLocationIDs.mapNotNull { id -> data.location(id)?.name }
            val locationsText = if (locationNames.isEmpty()) "" else locationNames.joinToString("; ")
            val active = data.activeMembershipOf(member.id, at)
            val plan = active?.let { data.planOf(it) }
            val allMemberships = data.membershipsOf(member.id)
            val activeMemberships = allMemberships.count { it.isUsable(data.planOf(it), at) }
            val checkIns = data.checkInsOf(member.id)
            val last30 = checkIns.count { it.date >= at - 30L * DAY_MILLIS }
            val lastCheckIn = checkIns.maxByOrNull { it.date }
            val totalPaid = data.paymentsOf(member.id).sumOf { it.amount }

            memberRows.add(
                listOf(
                    XlsxCell.text(member.firstName),
                    XlsxCell.text(member.lastName),
                    XlsxCell.text(member.phone),
                    XlsxCell.text(member.email),
                    XlsxCell.text(member.birthDate?.let { Fmt.shortDate(it) } ?: ""),
                    XlsxCell.text(member.taxCode),
                    XlsxCell.text(member.cardCode),
                    XlsxCell.text(if (member.isActive) "Attivo" else "Sospeso"),
                    XlsxCell.text(locationsText),
                    XlsxCell.flag(member.gdprConsent),
                    XlsxCell.flag(member.marketingConsent),
                    XlsxCell.text(Fmt.shortDate(member.createdAt)),
                    XlsxCell.text(member.notes),
                    XlsxCell.text(plan?.name ?: ""),
                    XlsxCell.text(active?.let { it.status(plan, at).title } ?: ""),
                    XlsxCell.text(plan?.type?.title ?: ""),
                    if (plan?.type == PlanType.credits && active != null) XlsxCell.int(active.creditsRemaining) else XlsxCell.Empty,
                    if (plan?.type == PlanType.credits) XlsxCell.int(plan.credits) else XlsxCell.Empty,
                    XlsxCell.text(active?.let { Fmt.shortDate(it.startDate) } ?: ""),
                    XlsxCell.text(active?.endDate?.let { Fmt.shortDate(it) } ?: ""),
                    active?.daysRemaining(at)?.let { XlsxCell.int(it) } ?: XlsxCell.Empty,
                    active?.let { XlsxCell.double(it.pricePaid) } ?: XlsxCell.Empty,
                    XlsxCell.int(activeMemberships),
                    XlsxCell.int(allMemberships.size),
                    XlsxCell.int(checkIns.size),
                    XlsxCell.int(last30),
                    XlsxCell.text(lastCheckIn?.let { "${Fmt.shortDate(it.date)} ${Fmt.shortTime(it.date)}" } ?: ""),
                    XlsxCell.double(totalPaid)
                )
            )
        }

        val membershipRows = mutableListOf<List<XlsxCell>>()
        membershipRows.add(MEMBERSHIP_HEADERS.map { XlsxCell.Text(it) })
        val sortedMemberships = data.memberships.sortedWith(
            compareBy(
                { data.member(it.memberId)?.lastName?.lowercase() ?: "" },
                { data.member(it.memberId)?.firstName?.lowercase() ?: "" },
                { -it.startDate }
            )
        )
        for (membership in sortedMemberships) {
            val member = data.member(membership.memberId)
            val plan = data.planOf(membership)
            val location = data.location(membership.purchasedAtLocationId)
            membershipRows.add(
                listOf(
                    XlsxCell.text(member?.cardCode ?: ""),
                    XlsxCell.text(member?.firstName ?: ""),
                    XlsxCell.text(member?.lastName ?: ""),
                    XlsxCell.text(plan?.name ?: ""),
                    XlsxCell.text(plan?.type?.title ?: ""),
                    XlsxCell.text(membership.status(plan, at).title),
                    XlsxCell.int(membership.creditsRemaining),
                    if (plan != null) XlsxCell.int(plan.credits) else XlsxCell.Empty,
                    XlsxCell.text(Fmt.shortDate(membership.startDate)),
                    XlsxCell.text(membership.endDate?.let { Fmt.shortDate(it) } ?: ""),
                    membership.daysRemaining(at)?.let { XlsxCell.int(it) } ?: XlsxCell.Empty,
                    XlsxCell.double(membership.pricePaid),
                    XlsxCell.text(location?.name ?: ""),
                    XlsxCell.flag(membership.isSuspended),
                    XlsxCell.text(membership.suspendedAt?.let { Fmt.shortDate(it) } ?: ""),
                    XlsxCell.int(membership.freezeCount),
                    XlsxCell.flag(membership.isCancelled),
                    XlsxCell.int(membership.graceDays),
                    XlsxCell.text(membership.notes),
                    XlsxCell.text(Fmt.shortDate(membership.createdAt))
                )
            )
        }

        val checkInRows = mutableListOf<List<XlsxCell>>()
        checkInRows.add(CHECKIN_HEADERS.map { XlsxCell.Text(it) })
        for (checkIn in data.checkIns.sortedByDescending { it.date }) {
            val member = data.member(checkIn.memberId)
            checkInRows.add(
                listOf(
                    XlsxCell.text("${Fmt.shortDate(checkIn.date)} ${Fmt.shortTime(checkIn.date)}"),
                    XlsxCell.text(member?.cardCode ?: ""),
                    XlsxCell.text(member?.firstName ?: ""),
                    XlsxCell.text(member?.lastName ?: ""),
                    XlsxCell.text(checkIn.kind.title),
                    XlsxCell.text(data.location(checkIn.locationId)?.name ?: ""),
                    XlsxCell.double(checkIn.amountPaid),
                    XlsxCell.text(checkIn.operatorName),
                    XlsxCell.text(checkIn.note)
                )
            )
        }

        val paymentRows = mutableListOf<List<XlsxCell>>()
        paymentRows.add(PAYMENT_HEADERS.map { XlsxCell.Text(it) })
        for (payment in data.payments.sortedByDescending { it.date }) {
            val member = data.member(payment.memberId)
            paymentRows.add(
                listOf(
                    XlsxCell.text("${Fmt.shortDate(payment.date)} ${Fmt.shortTime(payment.date)}"),
                    XlsxCell.text(member?.cardCode ?: ""),
                    XlsxCell.text(member?.firstName ?: ""),
                    XlsxCell.text(member?.lastName ?: ""),
                    XlsxCell.double(payment.amount),
                    XlsxCell.text(payment.method.title),
                    XlsxCell.text(payment.kindDescription),
                    XlsxCell.text(data.location(payment.locationId)?.name ?: ""),
                    XlsxCell.text(payment.receiptNumber),
                    XlsxCell.text(payment.note)
                )
            )
        }

        return XlsxWriter.write(
            listOf(
                XlsxSheet(SHEET_MEMBERS, memberRows),
                XlsxSheet(SHEET_MEMBERSHIPS, membershipRows),
                XlsxSheet(SHEET_CHECKINS, checkInRows),
                XlsxSheet(SHEET_PAYMENTS, paymentRows)
            )
        )
    }

    suspend fun import(
        dao: AppDao,
        bytes: ByteArray,
        actor: String = "Sistema",
        at: Long = now()
    ): MemberImportResult {
        val workbook = XlsxReader.read(bytes)
        val sheet = workbook.firstOrNull { it.name.trim().equals(SHEET_MEMBERS, ignoreCase = true) } ?: workbook.first()
        val rows = sheet.rows
        val headerIndex = rows.indexOfFirst { row ->
            val keys = row.map { headerKey(it) }.toSet()
            "nome" in keys && "cognome" in keys
        }
        if (headerIndex < 0) {
            throw MemberImportException(listOf("Intestazioni non valide: servono almeno le colonne Nome e Cognome."))
        }
        val columns = mutableMapOf<String, Int>()
        rows[headerIndex].forEachIndexed { index, cell ->
            val field = HEADER_FIELDS[headerKey(cell)] ?: return@forEachIndexed
            if (field !in columns) columns[field] = index
        }

        val locations = dao.locations()
        val locationsByName = locations.associateBy { normalizeText(it.name) }
        val existingMembers = dao.members()
        val existingPlans = dao.plans()
        val existingMemberships = dao.memberships()

        val existingCards = mutableMapOf<String, MemberEntity>()
        val existingTaxCodes = mutableMapOf<String, MutableList<MemberEntity>>()
        val existingEmails = mutableMapOf<String, MutableList<MemberEntity>>()
        for (member in existingMembers) {
            val card = member.cardCode.trim().uppercase(Locale.ITALIAN)
            if (card.isNotEmpty()) existingCards[card] = member
            val tax = member.taxCode.trim().uppercase(Locale.ITALIAN)
            if (tax.isNotEmpty()) existingTaxCodes.getOrPut(tax) { mutableListOf() }.add(member)
            val email = member.email.trim().lowercase(Locale.ITALIAN)
            if (email.isNotEmpty()) existingEmails.getOrPut(email) { mutableListOf() }.add(member)
        }

        val plansByName = existingPlans.associateByTo(mutableMapOf()) { planKey(it.name) }
        val pendingNewPlans = LinkedHashMap<String, MembershipPlanEntity>()
        val usedCardsInFile = mutableSetOf<String>()
        val matchedExistingIds = mutableSetOf<String>()
        val fileTaxCodes = mutableMapOf<String, Int>()
        val fileEmails = mutableMapOf<String, Int>()
        val errors = mutableListOf<String>()

        val pendingNewMembers = mutableListOf<MemberEntity>()
        val pendingUpdatedMembers = mutableListOf<MemberEntity>()
        val pendingNewMemberships = mutableListOf<MembershipEntity>()
        val pendingUpdatedMemberships = mutableListOf<MembershipEntity>()

        fun column(field: String): Int? = columns[field]
        fun raw(row: List<String>, field: String): String? = column(field)?.let { row.getOrNull(it)?.trim() ?: "" }

        val dataRows = rows.drop(headerIndex + 1)
        for ((offset, row) in dataRows.withIndex()) {
            if (row.all { it.isBlank() }) continue
            val rowNumber = headerIndex + offset + 2
            val errorCountBefore = errors.size
            fun failed(): Boolean = errors.size > errorCountBefore
            fun fail(message: String) {
                errors.add("Riga $rowNumber: $message")
            }

            val rowCard = raw(row, "cardCode")?.trim()?.uppercase(Locale.ITALIAN).orEmpty()
            val rowTax = raw(row, "taxCode")?.trim()?.uppercase(Locale.ITALIAN).orEmpty()
            val rowEmail = raw(row, "email")?.trim()?.lowercase(Locale.ITALIAN).orEmpty()

            var existing: MemberEntity? = null
            if (rowCard.isNotEmpty()) existing = existingCards[rowCard]
            if (existing == null && rowTax.isNotEmpty()) {
                val matches = existingTaxCodes[rowTax].orEmpty()
                if (matches.size == 1) existing = matches.first()
                else if (matches.size > 1) fail("il codice fiscale $rowTax corrisponde a più iscritti.")
            }
            if (existing == null && rowEmail.isNotEmpty()) {
                val matches = existingEmails[rowEmail].orEmpty()
                if (matches.size == 1) existing = matches.first()
                else if (matches.size > 1) fail("l'email $rowEmail corrisponde a più iscritti.")
            }
            if (existing != null && existing.id in matchedExistingIds) {
                fail("l'iscritto ${existing.firstName} ${existing.lastName} compare più volte nel file.")
            }

            var cardCode = existing?.cardCode ?: ""
            if (column("cardCode") != null) {
                cardCode = if (existing != null && rowCard.isEmpty()) existing.cardCode else rowCard
            }
            if (cardCode.isEmpty()) {
                cardCode = generateCardCode(existingCards.keys + usedCardsInFile)
            }
            val cardKey = cardCode.uppercase(Locale.ITALIAN)
            if (rowCard.isNotEmpty()) {
                if (cardKey in usedCardsInFile) fail("codice tessera $cardCode duplicato nel file.")
                val owner = existingCards[cardKey]
                if (owner != null && owner.id != existing?.id) {
                    fail("il codice tessera $cardCode è già usato da ${owner.firstName} ${owner.lastName}.")
                }
            }

            val firstName = raw(row, "firstName") ?: existing?.firstName ?: ""
            val lastName = raw(row, "lastName") ?: existing?.lastName ?: ""
            if (firstName.isEmpty()) fail("inserisci il nome.")
            if (lastName.isEmpty()) fail("inserisci il cognome.")

            val phone = raw(row, "phone") ?: existing?.phone ?: ""
            val email = raw(row, "email") ?: existing?.email ?: ""
            val taxCode = (raw(row, "taxCode") ?: existing?.taxCode ?: "").uppercase(Locale.ITALIAN)

            if (existing == null) {
                if (rowTax.isNotEmpty()) {
                    val previous = fileTaxCodes[rowTax]
                    if (previous != null) fail("codice fiscale $rowTax duplicato nel file (già presente alla riga $previous).")
                }
                if (rowEmail.isNotEmpty()) {
                    val previous = fileEmails[rowEmail]
                    if (previous != null) fail("email $rowEmail duplicata nel file (già presente alla riga $previous).")
                }
            }

            val birthDate: Long? = if (column("birthDate") != null) {
                val value = raw(row, "birthDate").orEmpty()
                if (value.isEmpty()) null else {
                    val parsed = parseDate(value)
                    if (parsed == null) { fail("data di nascita non valida: \"$value\"."); null } else parsed
                }
            } else existing?.birthDate

            val createdAt: Long = if (column("createdAt") != null) {
                val value = raw(row, "createdAt").orEmpty()
                if (value.isEmpty()) existing?.createdAt ?: at.startOfDay()
                else {
                    val parsed = parseDate(value)
                    if (parsed == null) { fail("data iscrizione non valida: \"$value\"."); existing?.createdAt ?: at.startOfDay() } else parsed
                }
            } else existing?.createdAt ?: at.startOfDay()

            val isActive: Boolean = if (column("active") != null) {
                val value = raw(row, "active").orEmpty()
                if (value.isEmpty()) existing?.isActive ?: true
                else parseBool(value) ?: run { fail("stato iscritto non valido: \"$value\" (usare Attivo/Sospeso)."); existing?.isActive ?: true }
            } else existing?.isActive ?: true

            val gdpr: Boolean = if (column("gdpr") != null) {
                val value = raw(row, "gdpr").orEmpty()
                if (value.isEmpty()) existing?.gdprConsent ?: false
                else parseBool(value) ?: run { fail("consenso privacy non valido: \"$value\" (usare Sì/No)."); existing?.gdprConsent ?: false }
            } else existing?.gdprConsent ?: false

            val marketing: Boolean = if (column("marketing") != null) {
                val value = raw(row, "marketing").orEmpty()
                if (value.isEmpty()) existing?.marketingConsent ?: false
                else parseBool(value) ?: run { fail("consenso marketing non valido: \"$value\" (usare Sì/No)."); existing?.marketingConsent ?: false }
            } else existing?.marketingConsent ?: false

            val notes = raw(row, "notes") ?: existing?.notes ?: ""

            var allowedLocationIds = existing?.allowedLocationIDs ?: emptyList()
            if (column("locations") != null) {
                val value = raw(row, "locations").orEmpty()
                val normalized = normalizeText(value)
                allowedLocationIds = if (normalized.isEmpty() || normalized in listOf("tutte le sedi", "tutte", "tutti", "-")) {
                    emptyList()
                } else {
                    val ids = mutableListOf<String>()
                    val parts = (if (value.contains(";")) value.split(";") else value.split(","))
                        .map { it.trim() }.filter { it.isNotEmpty() }
                    for (part in parts) {
                        val location = locationsByName[normalizeText(part)]
                        if (location == null) fail("sede \"$part\" non trovata.")
                        else if (location.id !in ids) ids.add(location.id)
                    }
                    ids
                }
            }

            // Abbonamento attivo (facoltativo)
            var localNewPlan: MembershipPlanEntity? = null
            var newMembershipLocal: MembershipEntity? = null
            var updatedMembershipLocal: MembershipEntity? = null
            val activePlanRaw = raw(row, "activePlan").orEmpty()
            if (activePlanRaw.isNotEmpty()) {
                val pKey = planKey(activePlanRaw)
                val startRaw = raw(row, "membershipStart").orEmpty()
                val endRaw = raw(row, "membershipEnd").orEmpty()
                val startDate = if (startRaw.isEmpty()) null else parseDate(startRaw) ?: run {
                    fail("inizio abbonamento non valido: \"$startRaw\"."); null
                }
                val endDate = if (endRaw.isEmpty()) null else parseDate(endRaw) ?: run {
                    fail("scadenza abbonamento non valida: \"$endRaw\"."); null
                }
                val creditsRemainingRaw = raw(row, "creditsRemaining").orEmpty()
                val creditsTotalRaw = raw(row, "creditsIncluded").orEmpty()
                val priceRaw = raw(row, "membershipPrice").orEmpty()
                val creditsRemainingParsed: Int? = when {
                    creditsRemainingRaw.isEmpty() -> null
                    else -> creditsRemainingRaw.toIntOrNull()?.takeIf { it >= 0 }
                        ?: run { fail("crediti residui non validi: \"$creditsRemainingRaw\"."); null }
                }
                val creditsTotalParsed: Int? = when {
                    creditsTotalRaw.isEmpty() -> null
                    else -> creditsTotalRaw.toIntOrNull()?.takeIf { it >= 0 }
                        ?: run { fail("crediti inclusi non validi: \"$creditsTotalRaw\"."); null }
                }
                val priceParsed: Double? = when {
                    priceRaw.isEmpty() -> null
                    else -> parseAmount(priceRaw) ?: run { fail("prezzo abbonamento non valido: \"$priceRaw\"."); null }
                }

                var plan = plansByName[pKey]
                if (plan == null) {
                    val typeRaw = raw(row, "planType").orEmpty()
                    val type = when (normalizeText(typeRaw)) {
                        "", "a tempo", "atempo", "time", "tempo" -> {
                            if (typeRaw.isEmpty()) {
                                if (creditsRemainingRaw.isNotEmpty() || creditsTotalRaw.isNotEmpty()) PlanType.credits else PlanType.time
                            } else PlanType.time
                        }
                        "a ingressi", "aingressi", "credits", "ingressi", "crediti" -> PlanType.credits
                        else -> {
                            fail("tipo piano non valido: \"$typeRaw\" (usare A ingressi/A tempo).")
                            null
                        }
                    }
                    val resolvedType = type ?: PlanType.time
                    val tempStart = startDate ?: at.startOfDay()
                    val duration = if (resolvedType == PlanType.time && endDate != null) {
                        max(1, tempStart.startOfDay().daysBetween(endDate.startOfDay()))
                    } else if (resolvedType == PlanType.time) 30 else 0
                    val createdPlan = MembershipPlanEntity(
                        id = UUID.randomUUID().toString(),
                        name = activePlanRaw.trim(),
                        type = resolvedType,
                        price = priceParsed ?: 0.0,
                        credits = if (resolvedType == PlanType.credits) (creditsTotalParsed ?: creditsRemainingParsed ?: 0) else 0,
                        durationDays = duration,
                        validityDays = 0,
                        maxFreezes = 1,
                        createdAt = at
                    )
                    localNewPlan = createdPlan
                    plan = createdPlan
                }

                val memberId = existing?.id ?: "pending"
                val candidates = existingMemberships.filter { membership ->
                    membership.memberId == memberId && planNameKey(membership, existingPlans, pendingNewPlans) == pKey
                }
                val matchedMembership = if (startDate != null) {
                    candidates.firstOrNull { it.startDate.startOfDay() == startDate.startOfDay() }
                } else {
                    candidates.maxByOrNull { it.startDate }
                }
                val resolvedStart = startDate ?: matchedMembership?.startDate ?: at.startOfDay()
                val resolvedEnd = when {
                    endDate != null -> endDate
                    matchedMembership != null -> matchedMembership.endDate
                    plan != null && plan.type == PlanType.time -> resolvedStart.addDaysKeepingTime(max(plan.durationDays, 1))
                    plan != null && plan.type == PlanType.credits && plan.validityDays > 0 -> resolvedStart.addDaysKeepingTime(plan.validityDays)
                    else -> null
                }
                val creditsRemaining = if (plan?.type == PlanType.credits) {
                    creditsRemainingParsed ?: matchedMembership?.creditsRemaining ?: plan.credits
                } else 0
                val pricePaid = priceParsed ?: matchedMembership?.pricePaid ?: plan?.price ?: 0.0
                val statusKey = normalizeText(raw(row, "membershipStatus").orEmpty())
                val suspended = when {
                    statusKey.isEmpty() -> matchedMembership?.isSuspended ?: false
                    statusKey in listOf("sospeso", "sospesa", "suspended") -> true
                    else -> false
                }
                val cancelled = when {
                    statusKey.isEmpty() -> matchedMembership?.isCancelled ?: false
                    statusKey in listOf("annullato", "annullata", "cancelled") -> true
                    else -> false
                }
                if (plan != null) {
                    if (matchedMembership != null) {
                        updatedMembershipLocal = matchedMembership.copy(
                            planId = plan.id,
                            startDate = resolvedStart,
                            endDate = resolvedEnd,
                            creditsRemaining = creditsRemaining,
                            pricePaid = pricePaid,
                            isSuspended = suspended,
                            isCancelled = cancelled
                        )
                    } else {
                        newMembershipLocal = MembershipEntity(
                            memberId = memberId,
                            planId = plan.id,
                            startDate = resolvedStart,
                            endDate = resolvedEnd,
                            creditsRemaining = creditsRemaining,
                            pricePaid = pricePaid,
                            isSuspended = suspended,
                            isCancelled = cancelled,
                            graceDays = plan.graceDays,
                            createdAt = at
                        )
                    }
                }
            }

            if (failed()) continue

            val memberId: String
            if (existing != null) {
                matchedExistingIds.add(existing.id)
                memberId = existing.id
                val oldCardKey = existing.cardCode.trim().uppercase(Locale.ITALIAN)
                if (oldCardKey.isNotEmpty() && oldCardKey != cardKey) existingCards.remove(oldCardKey)
                existingCards[cardKey] = existing
                pendingUpdatedMembers.add(
                    existing.copy(
                        firstName = firstName,
                        lastName = lastName,
                        phone = phone,
                        email = email,
                        birthDate = birthDate,
                        taxCode = taxCode,
                        cardCode = cardCode,
                        isActive = isActive,
                        allowedLocationIDs = allowedLocationIds,
                        gdprConsent = gdpr,
                        marketingConsent = marketing,
                        notes = notes,
                        createdAt = createdAt
                    )
                )
            } else {
                memberId = UUID.randomUUID().toString()
                val newMember = MemberEntity(
                    id = memberId,
                    firstName = firstName,
                    lastName = lastName,
                    phone = phone,
                    email = email,
                    birthDate = birthDate,
                    taxCode = taxCode,
                    cardCode = cardCode,
                    isActive = isActive,
                    allowedLocationIDs = allowedLocationIds,
                    gdprConsent = gdpr,
                    marketingConsent = marketing,
                    notes = notes,
                    createdAt = createdAt
                )
                pendingNewMembers.add(newMember)
                existingCards[cardKey] = newMember
                if (rowTax.isNotEmpty()) fileTaxCodes[rowTax] = rowNumber
                if (rowEmail.isNotEmpty()) fileEmails[rowEmail] = rowNumber
            }
            usedCardsInFile.add(cardKey)

            if (localNewPlan != null) {
                val newPlanKey = planKey(localNewPlan.name)
                pendingNewPlans[newPlanKey] = localNewPlan
                plansByName[newPlanKey] = localNewPlan
            }
            if (newMembershipLocal != null) {
                pendingNewMemberships.add(newMembershipLocal.copy(memberId = memberId))
            }
            if (updatedMembershipLocal != null) {
                pendingUpdatedMemberships.add(updatedMembershipLocal)
            }
        }

        if (errors.isNotEmpty()) throw MemberImportException(errors)

        for (plan in pendingNewPlans.values) dao.upsertPlan(plan)
        for (member in pendingNewMembers) dao.upsertMember(member)
        for (member in pendingUpdatedMembers) dao.upsertMember(member)
        for (membership in pendingNewMemberships) dao.upsertMembership(membership)
        for (membership in pendingUpdatedMemberships) dao.upsertMembership(membership)

        val result = MemberImportResult(
            createdMembers = pendingNewMembers.size,
            updatedMembers = pendingUpdatedMembers.size,
            createdMemberships = pendingNewMemberships.size,
            updatedMemberships = pendingUpdatedMemberships.size,
            createdPlans = pendingNewPlans.size
        )
        AuditService.log(dao, action = AuditActions.EXCEL_IMPORT, details = result.summary, actor = actor, at = at)
        return result
    }

    private fun planNameKey(
        membership: MembershipEntity,
        existingPlans: List<MembershipPlanEntity>,
        pendingNewPlans: Map<String, MembershipPlanEntity>
    ): String {
        val plan = existingPlans.firstOrNull { it.id == membership.planId }
            ?: pendingNewPlans.values.firstOrNull { it.id == membership.planId }
        return planKey(plan?.name ?: "")
    }

    private fun generateCardCode(used: Set<String>): String {
        val upper = used.map { it.uppercase(Locale.ITALIAN) }.toSet()
        var code: String
        var attempts = 0
        do {
            code = "T-${Random.nextInt(100000, 1000000)}"
            attempts++
        } while (code in upper && attempts < 5000)
        return code
    }

    private fun planKey(name: String): String = normalizeText(name)

    private fun normalizeText(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{M}+"), "").lowercase(Locale.ITALIAN)
    }

    private fun headerKey(value: String): String =
        normalizeText(value).replace(Regex("[^a-z0-9]"), "")

    private fun parseBool(value: String): Boolean? = when (normalizeText(value)) {
        "si", "s", "yes", "true", "1", "attivo", "attiva", "vero" -> true
        "no", "n", "false", "0", "sospeso", "sospesa", "disattivo", "disattiva", "falso" -> false
        else -> null
    }

    private fun parseAmount(value: String): Double? {
        val cleaned = value.trim().replace("€", "").replace(" ", "")
        return if (cleaned.contains(',')) {
            cleaned.replace(".", "").replace(',', '.').toDoubleOrNull()
        } else {
            cleaned.toDoubleOrNull()
        }
    }

    private fun parseDate(value: String): Long? {
        val text = value.trim()
        if (text.isEmpty()) return null
        val datePart = text.substringBefore(' ').substringBefore('T').trim()
        for ((regex, formatter) in dateFormats) {
            if (regex.matches(datePart)) {
                try {
                    return LocalDate.parse(datePart, formatter).toEpochMillis()
                } catch (_: Exception) {
                    return null
                }
            }
        }
        // Data seriale di Excel (es. 45123)
        val serial = text.replace(',', '.').toDoubleOrNull()
        if (serial != null && serial > 0 && serial < 2_958_466) {
            return LocalDate.of(1899, 12, 30).plusDays(serial.toLong()).toEpochMillis()
        }
        return null
    }

    private val HEADER_FIELDS: Map<String, String> = mapOf(
        "nome" to "firstName",
        "cognome" to "lastName",
        "telefono" to "phone",
        "email" to "email",
        "datadinascita" to "birthDate",
        "codicefiscale" to "taxCode",
        "codicetessera" to "cardCode",
        "statoiscritto" to "active",
        "attivo" to "active",
        "sediabilitate" to "locations",
        "sedi" to "locations",
        "consensoprivacy" to "gdpr",
        "consensogdpr" to "gdpr",
        "gdpr" to "gdpr",
        "consensomarketing" to "marketing",
        "marketing" to "marketing",
        "dataiscrizione" to "createdAt",
        "note" to "notes",
        "abbonamentoattivo" to "activePlan",
        "statoabbonamento" to "membershipStatus",
        "tipopiano" to "planType",
        "creditiresidui" to "creditsRemaining",
        "creditiinclusi" to "creditsIncluded",
        "inizioabbonamentoattivo" to "membershipStart",
        "scadenzaabbonamentoattivo" to "membershipEnd",
        "prezzoabbonamentoattivo" to "membershipPrice"
    )
}

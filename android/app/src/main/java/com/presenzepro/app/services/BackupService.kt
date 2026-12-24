package com.presenzepro.app.services

import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.core.now
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AuditLogEntity
import com.presenzepro.app.data.BookingEntity
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.CourseEntity
import com.presenzepro.app.data.CourseSessionEntity
import com.presenzepro.app.data.InstructorEntity
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.MembershipPlanEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.data.StaffUserEntity
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.domain.StaffRole
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64

data class BackupSettings(
    val businessName: String,
    val operatorName: String,
    val leadDays: Int,
    val lowCreditThreshold: Int,
    val blockDuplicateCheckIn: Boolean,
    val selectedLocationId: String?
)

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
    val hasSettings: Boolean
) {
    val totalRecords: Int
        get() = locations + rooms + members + plans + memberships + checkIns + payments +
            courses + sessions + bookings + instructors + staff + audits

    fun summaryText(): String = buildString {
        appendLine("La configurazione contiene:")
        appendLine("- $locations sedi, $rooms sale, $instructors istruttori, $staff operatori")
        appendLine("- $members iscritti, $plans piani, $memberships abbonamenti")
        appendLine("- $checkIns ingressi, $payments pagamenti, $courses corsi, $sessions lezioni")
        appendLine("- $bookings prenotazioni, $audits voci di registro")
        appendLine()
        append("Importandola verranno sostituiti tutti i dati presenti su questo dispositivo. PIN, blocco app, biometria e permesso notifiche non vengono trasferiti.")
    }
}

data class BackupImportResult(
    val settings: BackupSettings?,
    val locationIds: Set<String>
)

private data class ParsedBackup(
    val preview: BackupPreview,
    val locations: List<LocationEntity>,
    val rooms: List<RoomEntity>,
    val members: List<MemberEntity>,
    val plans: List<MembershipPlanEntity>,
    val memberships: List<MembershipEntity>,
    val checkIns: List<CheckInEntity>,
    val payments: List<PaymentEntity>,
    val courses: List<CourseEntity>,
    val sessions: List<CourseSessionEntity>,
    val bookings: List<BookingEntity>,
    val instructors: List<InstructorEntity>,
    val staff: List<StaffUserEntity>,
    val audits: List<AuditLogEntity>,
    val settings: BackupSettings?
)

/**
 * Configurazione completa in JSON, nello stesso formato dell'app iOS (BackupPayload v2).
 * I file v1 restano importabili; un file esportato da iPhone può essere importato su Android
 * e viceversa.
 */
object BackupService {

    const val VERSION = 2

    // ------------------------------------------------------------------ export

    suspend fun exportJson(dao: AppDao, settings: AppSettings? = null): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("exportedAt", iso(now()))

        root.put("locations", JSONArray().apply { dao.locations().forEach { put(locationToJson(it)) } })
        root.put("rooms", JSONArray().apply { dao.rooms().forEach { put(roomToJson(it)) } })
        root.put("members", JSONArray().apply { dao.members().forEach { put(memberToJson(it)) } })
        root.put("plans", JSONArray().apply { dao.plans().forEach { put(planToJson(it)) } })
        root.put("memberships", JSONArray().apply { dao.memberships().forEach { put(membershipToJson(it)) } })
        root.put("checkIns", JSONArray().apply { dao.checkIns().forEach { put(checkInToJson(it)) } })
        root.put("payments", JSONArray().apply { dao.payments().forEach { put(paymentToJson(it)) } })
        root.put("courses", JSONArray().apply { dao.courses().forEach { put(courseToJson(it)) } })
        root.put("sessions", JSONArray().apply { dao.sessions().forEach { put(sessionToJson(it)) } })
        root.put("bookings", JSONArray().apply { dao.bookings().forEach { put(bookingToJson(it)) } })
        root.put("instructors", JSONArray().apply { dao.instructors().forEach { put(instructorToJson(it)) } })
        root.put("staff", JSONArray().apply { dao.staff().forEach { put(staffToJson(it)) } })
        root.put("audits", JSONArray().apply { dao.audits().forEach { put(auditToJson(it)) } })
        if (settings != null) {
            root.put("settings", JSONObject().apply {
                put("businessName", settings.businessName)
                put("operatorName", settings.operatorName)
                put("leadDays", settings.leadDays)
                put("lowCreditThreshold", settings.lowCreditThreshold)
                put("blockDuplicateCheckIn", settings.blockDuplicateCheckIn)
                putOpt("selectedLocationID", settings.selectedLocationId)
            })
        }
        return root.toString(2)
    }

    suspend fun exportData(dao: AppDao, settings: AppSettings? = null): ByteArray =
        exportJson(dao, settings).toByteArray(Charsets.UTF_8)

    // ------------------------------------------------------------------ import

    /** Legge e valida il file senza modificare il database, per mostrare il riepilogo prima di importare. */
    suspend fun preview(data: ByteArray): BackupPreview = parse(String(data, Charsets.UTF_8)).preview

    /**
     * Importa una configurazione completa. L'intero JSON viene letto e validato PRIMA di
     * sostituire i dati; la sostituzione avviene in un'unica transazione Room, quindi un
     * errore non lascia il database a metà.
     */
    suspend fun importData(dao: AppDao, data: ByteArray): BackupImportResult =
        importJson(dao, String(data, Charsets.UTF_8))

    suspend fun importJson(dao: AppDao, json: String): BackupImportResult {
        val parsed = parse(json)
        dao.replaceAll(
            locations = parsed.locations,
            rooms = parsed.rooms,
            members = parsed.members,
            plans = parsed.plans,
            memberships = parsed.memberships,
            checkIns = parsed.checkIns,
            payments = parsed.payments,
            courses = parsed.courses,
            sessions = parsed.sessions,
            bookings = parsed.bookings,
            instructors = parsed.instructors,
            staff = parsed.staff,
            audits = parsed.audits
        )
        return BackupImportResult(
            settings = parsed.settings,
            locationIds = parsed.locations.map { it.id }.toSet()
        )
    }

    private fun parse(json: String): ParsedBackup {
        val root = JSONObject(json)
        val version = if (root.has("version") && !root.isNull("version")) root.getInt("version") else 1
        require(version in 1..VERSION) {
            if (version > VERSION) {
                "File creato da una versione più recente dell'app (versione ${version})."
            } else {
                "Versione della configurazione non supportata (${version})."
            }
        }

        val locations = root.optJSONArray("locations").mapObjects { locationFromJson(it) }
        val rooms = root.optJSONArray("rooms").mapObjects { roomFromJson(it) }
        val members = root.optJSONArray("members").mapObjects { memberFromJson(it) }
        val plans = root.optJSONArray("plans").mapObjects { planFromJson(it) }
        val memberships = root.optJSONArray("memberships").mapObjects { membershipFromJson(it) }
        val checkIns = root.optJSONArray("checkIns").mapObjects { checkInFromJson(it) }
        val payments = root.optJSONArray("payments").mapObjects { paymentFromJson(it) }
        val courses = root.optJSONArray("courses").mapObjects { courseFromJson(it) }
        val sessions = root.optJSONArray("sessions").mapObjects { sessionFromJson(it) }
        val bookings = root.optJSONArray("bookings").mapObjects { bookingFromJson(it) }
        val instructors = root.optJSONArray("instructors").mapObjects { instructorFromJson(it) }
        val staff = root.optJSONArray("staff").mapObjects { staffFromJson(it) }
        val audits = root.optJSONArray("audits").mapObjects { auditFromJson(it) }

        val settings = if (root.has("settings") && !root.isNull("settings")) {
            val raw = root.getJSONObject("settings")
            val locationId = raw.idOrNull("selectedLocationID")
                ?.takeIf { id -> locations.any { it.id == id } }
            BackupSettings(
                businessName = raw.optString("businessName", ""),
                operatorName = raw.optString("operatorName", "").ifBlank { "Titolare" },
                leadDays = raw.optInt("leadDays", 7).coerceIn(1, 30),
                lowCreditThreshold = raw.optInt("lowCreditThreshold", 2).coerceIn(0, 10),
                blockDuplicateCheckIn = raw.optBoolean("blockDuplicateCheckIn", true),
                selectedLocationId = locationId
            )
        } else {
            null
        }

        val preview = BackupPreview(
            version = version,
            exportedAt = if (root.has("exportedAt") && !root.isNull("exportedAt")) root.optString("exportedAt") else null,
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
            hasSettings = settings != null
        )
        return ParsedBackup(
            preview = preview,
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
            audits = audits,
            settings = settings
        )
    }

    /** Cancella tutti i dati, entità per entità (come la correzione applicata su iOS). */
    suspend fun clearAll(dao: AppDao) {
        dao.bookings().forEach { dao.deleteBooking(it) }
        dao.checkIns().forEach { dao.deleteCheckIn(it) }
        dao.payments().forEach { dao.deletePayment(it) }
        dao.sessions().forEach { dao.deleteSession(it) }
        dao.courses().forEach { dao.deleteCourse(it) }
        dao.memberships().forEach { dao.deleteMembership(it) }
        dao.plans().forEach { dao.deletePlan(it) }
        dao.members().forEach { dao.deleteMember(it) }
        dao.rooms().forEach { dao.deleteRoom(it) }
        dao.locations().forEach { dao.deleteLocation(it) }
        dao.instructors().forEach { dao.deleteInstructor(it) }
        dao.staff().forEach { dao.deleteStaff(it) }
        dao.audits().forEach { dao.deleteAudit(it) }
    }

    // ---------------------------------------------------------------- JSON <-> entity

    private fun iso(millis: Long): String =
        Instant.ofEpochMilli(millis).truncatedTo(ChronoUnit.SECONDS).toString()

    private fun isoOpt(millis: Long?): Any = millis?.let { iso(it) } ?: JSONObject.NULL

    private fun parseIso(value: String): Long = Instant.parse(value).toEpochMilli()

    private fun parseIsoOpt(obj: JSONObject, key: String): Long? =
        if (obj.isNull(key)) null else parseIso(obj.getString(key))

    private fun JSONObject.putOpt(key: String, value: String?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.idOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).ifEmpty { null }

    private fun JSONObject.intOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else getInt(key)

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val result = ArrayList<T>(length())
        for (i in 0 until length()) result.add(transform(getJSONObject(i)))
        return result
    }

    private fun locationToJson(e: LocationEntity) = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("address", e.address); put("city", e.city)
        put("postalCode", e.postalCode); put("phone", e.phone); put("email", e.email)
        put("colorHex", e.colorHex); put("openingHours", e.openingHours)
        put("singleEntryPrice", e.singleEntryPrice); put("isActive", e.isActive)
        put("createdAt", iso(e.createdAt))
    }

    private fun locationFromJson(o: JSONObject) = LocationEntity(
        id = o.getString("id"), name = o.getString("name"),
        address = o.optString("address", ""), city = o.optString("city", ""),
        postalCode = o.optString("postalCode", ""), phone = o.optString("phone", ""),
        email = o.optString("email", ""), colorHex = o.optString("colorHex", "#0E7C6B"),
        openingHours = o.optString("openingHours", ""),
        singleEntryPrice = o.optDouble("singleEntryPrice", 10.0),
        isActive = o.optBoolean("isActive", true),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun roomToJson(e: RoomEntity) = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("capacity", e.capacity); putOpt("locationID", e.locationId)
    }

    private fun roomFromJson(o: JSONObject) = RoomEntity(
        id = o.getString("id"), name = o.getString("name"),
        capacity = o.optInt("capacity", 12), locationId = o.idOrNull("locationID")
    )

    private fun memberToJson(e: MemberEntity) = JSONObject().apply {
        put("id", e.id); put("firstName", e.firstName); put("lastName", e.lastName)
        put("phone", e.phone); put("email", e.email); put("birthDate", isoOpt(e.birthDate))
        put("taxCode", e.taxCode); put("cardCode", e.cardCode)
        put("photoData", e.photoData?.let { Base64.getEncoder().encodeToString(it) } ?: JSONObject.NULL)
        put("isActive", e.isActive)
        put("allowedLocationIDs", JSONArray().apply { e.allowedLocationIDs.forEach { put(it) } })
        put("gdprConsent", e.gdprConsent); put("marketingConsent", e.marketingConsent)
        put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun memberFromJson(o: JSONObject) = MemberEntity(
        id = o.getString("id"), firstName = o.getString("firstName"), lastName = o.getString("lastName"),
        phone = o.optString("phone", ""), email = o.optString("email", ""),
        birthDate = parseIsoOpt(o, "birthDate"),
        taxCode = o.optString("taxCode", ""), cardCode = o.optString("cardCode", ""),
        photoData = if (o.isNull("photoData")) null else Base64.getDecoder().decode(o.getString("photoData")),
        isActive = o.optBoolean("isActive", true),
        allowedLocationIDs = o.optJSONArray("allowedLocationIDs").toStringList(),
        gdprConsent = o.optBoolean("gdprConsent", false),
        marketingConsent = o.optBoolean("marketingConsent", false),
        notes = o.optString("notes", ""),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun planToJson(e: MembershipPlanEntity) = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("type", e.type.name); put("price", e.price)
        put("credits", e.credits); put("durationDays", e.durationDays)
        put("validityDays", e.validityDays); put("graceDays", e.graceDays)
        put("maxFreezes", e.maxFreezes)
        put("allowedLocationIDs", JSONArray().apply { e.allowedLocationIDs.forEach { put(it) } })
        put("colorHex", e.colorHex); put("notes", e.notes); put("isActive", e.isActive)
        put("createdAt", iso(e.createdAt))
    }

    private fun planFromJson(o: JSONObject) = MembershipPlanEntity(
        id = o.getString("id"), name = o.getString("name"),
        type = PlanType.valueOf(o.getString("type")),
        price = o.optDouble("price", 0.0), credits = o.optInt("credits", 0),
        durationDays = o.optInt("durationDays", 30), validityDays = o.optInt("validityDays", 0),
        graceDays = o.optInt("graceDays", 0), maxFreezes = o.optInt("maxFreezes", 1),
        allowedLocationIDs = o.optJSONArray("allowedLocationIDs").toStringList(),
        colorHex = o.optString("colorHex", "#0E7C6B"), notes = o.optString("notes", ""),
        isActive = o.optBoolean("isActive", true),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun membershipToJson(e: MembershipEntity) = JSONObject().apply {
        put("id", e.id); putOpt("memberID", e.memberId); putOpt("planID", e.planId)
        put("startDate", iso(e.startDate)); put("endDate", isoOpt(e.endDate))
        put("creditsRemaining", e.creditsRemaining); put("pricePaid", e.pricePaid)
        putOpt("purchasedAtLocationID", e.purchasedAtLocationId)
        put("isSuspended", e.isSuspended); put("suspendedAt", isoOpt(e.suspendedAt))
        put("freezeCount", e.freezeCount); put("isCancelled", e.isCancelled)
        put("graceDays", e.graceDays); put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun membershipFromJson(o: JSONObject) = MembershipEntity(
        id = o.getString("id"), memberId = o.idOrNull("memberID"), planId = o.idOrNull("planID"),
        startDate = parseIso(o.getString("startDate")), endDate = parseIsoOpt(o, "endDate"),
        creditsRemaining = o.optInt("creditsRemaining", 0), pricePaid = o.optDouble("pricePaid", 0.0),
        purchasedAtLocationId = o.idOrNull("purchasedAtLocationID"),
        isSuspended = o.optBoolean("isSuspended", false), suspendedAt = parseIsoOpt(o, "suspendedAt"),
        freezeCount = o.optInt("freezeCount", 0), isCancelled = o.optBoolean("isCancelled", false),
        graceDays = o.optInt("graceDays", 0), notes = o.optString("notes", ""),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun checkInToJson(e: CheckInEntity) = JSONObject().apply {
        put("id", e.id); put("date", iso(e.date)); put("kind", e.kind.name)
        putOpt("memberID", e.memberId); putOpt("membershipID", e.membershipId)
        putOpt("locationID", e.locationId); put("amountPaid", e.amountPaid)
        put("operatorName", e.operatorName); put("note", e.note)
        putOpt("courseSessionID", e.courseSessionId)
    }

    private fun checkInFromJson(o: JSONObject) = CheckInEntity(
        id = o.getString("id"), date = parseIso(o.getString("date")),
        kind = CheckInKind.valueOf(o.optString("kind", "membership")),
        memberId = o.idOrNull("memberID"), membershipId = o.idOrNull("membershipID"),
        locationId = o.idOrNull("locationID"), amountPaid = o.optDouble("amountPaid", 0.0),
        operatorName = o.optString("operatorName", ""), note = o.optString("note", ""),
        courseSessionId = o.idOrNull("courseSessionID")
    )

    private fun paymentToJson(e: PaymentEntity) = JSONObject().apply {
        put("id", e.id); put("date", iso(e.date)); put("amount", e.amount); put("method", e.method.name)
        putOpt("memberID", e.memberId); putOpt("membershipID", e.membershipId)
        putOpt("locationID", e.locationId); put("receiptNumber", e.receiptNumber)
        put("kind", e.kind); put("note", e.note)
    }

    private fun paymentFromJson(o: JSONObject) = PaymentEntity(
        id = o.getString("id"), date = parseIso(o.getString("date")),
        amount = o.optDouble("amount", 0.0),
        method = PaymentMethod.valueOf(o.optString("method", "cash")),
        memberId = o.idOrNull("memberID"), membershipId = o.idOrNull("membershipID"),
        locationId = o.idOrNull("locationID"), receiptNumber = o.optString("receiptNumber", ""),
        kind = o.optString("kind", "membership"), note = o.optString("note", "")
    )

    private fun courseToJson(e: CourseEntity) = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("details", e.details); put("colorHex", e.colorHex)
        putOpt("locationID", e.locationId); putOpt("roomID", e.roomId); putOpt("instructorID", e.instructorId)
        put("capacity", e.capacity); put("durationMinutes", e.durationMinutes)
        put("weekday", e.weekday); put("startHour", e.startHour); put("startMinute", e.startMinute)
        put("isActive", e.isActive); put("createdAt", iso(e.createdAt))
    }

    private fun courseFromJson(o: JSONObject) = CourseEntity(
        id = o.getString("id"), name = o.getString("name"), details = o.optString("details", ""),
        colorHex = o.optString("colorHex", "#2563EB"), locationId = o.idOrNull("locationID"),
        roomId = o.idOrNull("roomID"), instructorId = o.idOrNull("instructorID"),
        capacity = o.optInt("capacity", 12), durationMinutes = o.optInt("durationMinutes", 60),
        weekday = o.optInt("weekday", 2), startHour = o.optInt("startHour", 18),
        startMinute = o.optInt("startMinute", 0), isActive = o.optBoolean("isActive", true),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun sessionToJson(e: CourseSessionEntity) = JSONObject().apply {
        put("id", e.id); put("startDate", iso(e.startDate)); put("endDate", iso(e.endDate))
        putOpt("courseID", e.courseId); putOpt("roomID", e.roomId); putOpt("instructorID", e.instructorId)
        put("capacityOverride", e.capacityOverride ?: JSONObject.NULL)
        put("isCancelled", e.isCancelled); put("notes", e.notes)
    }

    private fun sessionFromJson(o: JSONObject) = CourseSessionEntity(
        id = o.getString("id"), startDate = parseIso(o.getString("startDate")),
        endDate = parseIso(o.getString("endDate")), courseId = o.idOrNull("courseID"),
        roomId = o.idOrNull("roomID"), instructorId = o.idOrNull("instructorID"),
        capacityOverride = o.intOrNull("capacityOverride"),
        isCancelled = o.optBoolean("isCancelled", false), notes = o.optString("notes", "")
    )

    private fun bookingToJson(e: BookingEntity) = JSONObject().apply {
        put("id", e.id); put("createdAt", iso(e.createdAt)); put("status", e.status.name)
        putOpt("sessionID", e.sessionId); putOpt("memberID", e.memberId); put("note", e.note)
    }

    private fun bookingFromJson(o: JSONObject) = BookingEntity(
        id = o.getString("id"), createdAt = parseIso(o.getString("createdAt")),
        status = BookingStatus.valueOf(o.optString("status", "confirmed")),
        sessionId = o.idOrNull("sessionID"), memberId = o.idOrNull("memberID"),
        note = o.optString("note", "")
    )

    private fun instructorToJson(e: InstructorEntity) = JSONObject().apply {
        put("id", e.id); put("firstName", e.firstName); put("lastName", e.lastName)
        put("phone", e.phone); put("email", e.email); put("colorHex", e.colorHex)
        put("locationIDs", JSONArray().apply { e.locationIDs.forEach { put(it) } })
        put("isActive", e.isActive); put("notes", e.notes); put("createdAt", iso(e.createdAt))
    }

    private fun instructorFromJson(o: JSONObject) = InstructorEntity(
        id = o.getString("id"), firstName = o.getString("firstName"), lastName = o.getString("lastName"),
        phone = o.optString("phone", ""), email = o.optString("email", ""),
        colorHex = o.optString("colorHex", "#2563EB"),
        locationIDs = o.optJSONArray("locationIDs").toStringList(),
        isActive = o.optBoolean("isActive", true), notes = o.optString("notes", ""),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun staffToJson(e: StaffUserEntity) = JSONObject().apply {
        put("id", e.id); put("name", e.name); put("role", e.role.name)
        putOpt("locationID", e.locationId); put("isActive", e.isActive); put("createdAt", iso(e.createdAt))
    }

    private fun staffFromJson(o: JSONObject) = StaffUserEntity(
        id = o.getString("id"), name = o.getString("name"),
        role = StaffRole.valueOf(o.optString("role", "receptionist")),
        locationId = o.idOrNull("locationID"), isActive = o.optBoolean("isActive", true),
        createdAt = parseIso(o.getString("createdAt"))
    )

    private fun auditToJson(e: AuditLogEntity) = JSONObject().apply {
        put("id", e.id); put("date", iso(e.date)); put("actor", e.actor)
        put("action", e.action); put("details", e.details)
    }

    private fun auditFromJson(o: JSONObject) = AuditLogEntity(
        id = o.getString("id"), date = parseIso(o.getString("date")),
        actor = o.optString("actor", ""), action = o.optString("action", ""),
        details = o.optString("details", "")
    )
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    val list = ArrayList<String>(length())
    for (i in 0 until length()) {
        val value = optString(i, "")
        if (value.isNotEmpty()) list.add(value)
    }
    return list
}

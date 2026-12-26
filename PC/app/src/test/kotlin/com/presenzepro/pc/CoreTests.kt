package com.presenzepro.pc

import com.presenzepro.pc.core.AppSettings
import com.presenzepro.pc.core.AuditActions
import com.presenzepro.pc.core.BackupSection
import com.presenzepro.pc.core.BackupService
import com.presenzepro.pc.core.BookingStatus
import com.presenzepro.pc.core.CheckInOps
import com.presenzepro.pc.core.ConfigStore
import com.presenzepro.pc.core.CsvExporter
import com.presenzepro.pc.core.DemoData
import com.presenzepro.pc.core.DomainException
import com.presenzepro.pc.core.ExcelExports
import com.presenzepro.pc.core.Location
import com.presenzepro.pc.core.Member
import com.presenzepro.pc.core.MembershipPlan
import com.presenzepro.pc.core.PaymentMethod
import com.presenzepro.pc.core.PlanType
import com.presenzepro.pc.core.ReportExport
import com.presenzepro.pc.core.Reporting
import com.presenzepro.pc.core.Room
import com.presenzepro.pc.core.SchedulingOps
import com.presenzepro.pc.core.SectionDependencies
import com.presenzepro.pc.core.StoreData
import com.presenzepro.pc.core.SubscriptionOps
import com.presenzepro.pc.core.addDays
import com.presenzepro.pc.core.addDaysKeepingTime
import com.presenzepro.pc.core.now
import com.presenzepro.pc.core.startOfDay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CoreTests {

    private fun baseData(): StoreData {
        val location = Location(name = "Sede PC")
        val plan = MembershipPlan(name = "Pacchetto 10", type = PlanType.credits, price = 80.0, credits = 10, validityDays = 180)
        val member = Member(firstName = "Anna", lastName = "Bianchi", cardCode = "C-1")
        return StoreData(
            settings = AppSettings(businessName = "Studio Fit", selectedLocationId = location.id),
            locations = listOf(location),
            plans = listOf(plan),
            members = listOf(member)
        )
    }

    @Test
    fun exportUsesVersion3AndIncludedSections() {
        val data = baseData()
        val json = BackupService.exportJson(data, setOf(BackupSection.SETTINGS, BackupSection.MEMBERS))
        val root = Json.parseToJsonElement(json).jsonObject
        assertEquals(3, root["version"]!!.jsonPrimitive.content.toInt())
        assertEquals("[\"settings\",\"members\"]", root["includedSections"].toString())
        assertNotNull(root["settings"])
        assertNotNull(root["members"])
        assertEquals(null, root["locations"])
        assertEquals(null, root["plans"])
        val preview = BackupService.preview(json.toByteArray())
        assertTrue(preview.isPartial)
        assertEquals(setOf(BackupSection.SETTINGS, BackupSection.MEMBERS), preview.sections)
        assertTrue(preview.summaryText().contains("sostituite solo le sezioni incluse"))
    }

    @Test
    fun fullExportImportRoundTrip() {
        val data = baseData()
        val json = BackupService.exportJson(data)
        val inspection = BackupService.inspect(json, StoreData())
        assertTrue(inspection.canImport, inspection.problems.toString())
        val restored = BackupService.apply(StoreData(), inspection)
        assertEquals(data.members.map { it.id to it.fullName }, restored.members.map { it.id to it.fullName })
        assertEquals(data.locations.map { it.id to it.name }, restored.locations.map { it.id to it.name })
        assertEquals(data.plans.map { it.id to it.name }, restored.plans.map { it.id to it.name })
        assertEquals(data.settings, restored.settings)
        assertEquals(0, inspection.diffs.first { it.section == BackupSection.SETTINGS }.added)
    }

    @Test
    fun version2FileIsImportedAsFullConfiguration() {
        val data = baseData()
        val json = BackupService.exportJson(data)
        val v2 = json.replace("\"version\": 3", "\"version\": 2")
            .replace(Regex("\\s*\"includedSections\": \\[[^\\]]*\\],?"), "")
        val inspection = BackupService.inspect(v2, StoreData())
        assertTrue(inspection.canImport, inspection.problems.toString())
        assertEquals(BackupSection.ALL, inspection.preview.sections)
        val restored = BackupService.apply(StoreData(), inspection)
        assertEquals(1, restored.members.size)
        assertEquals("Studio Fit", restored.settings.businessName)
    }

    @Test
    fun version3RequiresIncludedSections() {
        val json = BackupService.exportJson(baseData()).replace(Regex("\\s*\"includedSections\": \\[[^\\]]*\\],?"), "")
        val error = assertFailsWith<IllegalArgumentException> { BackupService.inspect(json, StoreData()) }
        assertTrue(error.message!!.contains("manca l'elenco delle sezioni incluse"))
    }

    @Test
    fun futureVersionIsRejected() {
        val json = BackupService.exportJson(baseData()).replace("\"version\": 3", "\"version\": 99")
        val error = assertFailsWith<IllegalArgumentException> { BackupService.inspect(json, StoreData()) }
        assertTrue(error.message!!.contains("versione più recente"))
    }

    @Test
    fun selectiveImportReplacesOnlyIncludedSections() {
        val local = baseData()
        val imported = baseData().let { d ->
            val newMember = Member(firstName = "Sara", lastName = "Verdi", cardCode = "C-9")
            d.copy(
                members = listOf(newMember),
                settings = d.settings.copy(businessName = "Solo PC", leadDays = 12)
            )
        }
        val json = BackupService.exportJson(imported, setOf(BackupSection.SETTINGS, BackupSection.MEMBERS))
        val inspection = BackupService.inspect(json, local)
        assertTrue(inspection.canImport, inspection.problems.toString())
        assertEquals(setOf(BackupSection.SETTINGS, BackupSection.MEMBERS), inspection.preview.sections)
        val result = BackupService.apply(local, inspection)
        assertEquals(listOf("Sara"), result.members.map { it.firstName })
        assertEquals("Solo PC", result.settings.businessName)
        assertEquals(12, result.settings.leadDays)
        assertEquals(local.locations, result.locations)
        assertEquals(local.plans, result.plans)
        // Le sezioni non incluse restano identiche e non compaiono tra quelle sostituite.
        assertEquals(1, inspection.untouchedDiffs.count { it.section == BackupSection.LOCATIONS })
        assertTrue(inspection.replacedDiffs.none { it.section == BackupSection.LOCATIONS })
    }

    @Test
    fun partialImportRejectsMissingReferencesWithoutChangingData() {
        val source = baseData().let { d ->
            val location = d.locations.single()
            val plan = d.plans.single()
            val member = d.members.single()
            val sold = SubscriptionOps.sellMembership(
                d, member, plan, location, now().startOfDay(), 80.0, PaymentMethod.cash, "Test"
            )
            sold.first
        }
        val json = BackupService.exportJson(source, setOf(BackupSection.MEMBERSHIPS))
        val inspection = BackupService.inspect(json, StoreData())
        assertFalse(inspection.canImport)
        assertTrue(inspection.problems.any { it.contains("iscritto mancante") })
        assertTrue(BackupService.referenceErrorMessage(inspection.problems).contains("riferimenti mancanti"))
        assertFailsWith<IllegalArgumentException> { BackupService.apply(StoreData(), inspection) }
    }

    @Test
    fun partialImportValidatesCombinedImportedAndExistingData() {
        val existing = baseData()
        val otherLocation = Location(name = "Altra sede")
        val plan = MembershipPlan(name = "Mensile", type = PlanType.time, price = 60.0, durationDays = 30)
        val member = existing.members.single()
        val source = StoreData(locations = listOf(otherLocation), plans = listOf(plan))
        val memberships = SubscriptionOps.createMembership(
            existing.copy(locations = existing.locations + otherLocation, plans = existing.plans + plan),
            member, plan, otherLocation.id, now().startOfDay(), 60.0, "Test"
        ).first.memberships
        val imported = source.copy(memberships = memberships)
        // Il file contiene solo gli abbonamenti: sul PC esistono già iscritto, piano e sede.
        val json = BackupService.exportJson(imported, setOf(BackupSection.MEMBERSHIPS))
        val destination = existing.copy(locations = existing.locations + otherLocation, plans = existing.plans + plan)
        val inspection = BackupService.inspect(json, destination)
        assertTrue(inspection.canImport, inspection.problems.toString())
        val applied = BackupService.apply(destination, inspection)
        assertEquals(1, applied.memberships.size)
        assertEquals(destination.members, applied.members)
    }

    @Test
    fun replacingLocationsWithDifferentIdsBlocksExistingDependentSections() {
        val existing = baseData().let { d ->
            SubscriptionOps.sellMembership(
                d, d.members.single(), d.plans.single(), d.locations.single(),
                now().startOfDay(), 80.0, PaymentMethod.card, "Test"
            ).first
        }
        val newLocation = Location(name = "Nuova sede")
        val json = BackupService.exportJson(StoreData(locations = listOf(newLocation)), setOf(BackupSection.LOCATIONS))
        val inspection = BackupService.inspect(json, existing)
        assertFalse(inspection.canImport)
        assertTrue(inspection.problems.any { it.contains("sede") })
    }

    @Test
    fun importedSettingsSelectedLocationIsValidated() {
        val data = baseData().let { d ->
            d.copy(settings = d.settings.copy(selectedLocationId = "missing-location"))
        }
        val json = BackupService.exportJson(data, setOf(BackupSection.SETTINGS))
        val inspection = BackupService.inspect(json, baseData())
        assertTrue(inspection.canImport, inspection.problems.toString())
        val result = BackupService.apply(baseData(), inspection)
        assertEquals(null, result.settings.selectedLocationId)
    }

    @Test
    fun sectionDependenciesIncludeTransitiveReferences() {
        val missing = SectionDependencies.missingFor(setOf(BackupSection.CHECK_INS, BackupSection.BOOKINGS))
        assertTrue(BackupSection.MEMBERS in missing)
        assertTrue(BackupSection.MEMBERSHIPS in missing)
        assertTrue(BackupSection.PLANS in missing)
        assertTrue(BackupSection.LOCATIONS in missing)
        assertTrue(BackupSection.SESSIONS in missing)
        assertTrue(BackupSection.COURSES in missing)
        assertTrue(BackupSection.ROOMS in missing)
        assertTrue(BackupSection.INSTRUCTORS in missing)
        val withDeps = SectionDependencies.withDependencies(setOf(BackupSection.CHECK_INS, BackupSection.BOOKINGS))
        assertTrue(BackupSection.LOCATIONS in withDeps)
        assertTrue(BackupSection.MEMBERSHIPS in withDeps)
        assertFalse(BackupSection.STAFF in withDeps)
        assertFalse(BackupSection.AUDITS in withDeps)
    }

    @Test
    fun portableDataDirectoryIsBesideJarAndCanBeOverridden() {
        val dir = Files.createTempDirectory("presenze-portable-test")
        val previous = System.getProperty(ConfigStore.DATA_DIR_PROPERTY)
        try {
            val jar = dir.resolve("app").resolve("Presenze Pro-windows-x64-1.0.4.jar")
            assertEquals(
                dir.resolve("app").resolve("dati"),
                ConfigStore.portableDirectory(jar, dir)
            )
            assertEquals(dir.resolve("dati"), ConfigStore.portableDirectory(null, dir))

            val store = ConfigStore(ConfigStore.portableDirectory(jar, dir))
            store.save(baseData())
            assertTrue(Files.exists(dir.resolve("app").resolve("dati").resolve("configurazione.json")))
            assertEquals(
                dir.resolve("app").resolve("dati").resolve("backups"),
                store.backupDirectory
            )

            val overrideDir = dir.resolve("cartella-personalizzata")
            System.setProperty(ConfigStore.DATA_DIR_PROPERTY, overrideDir.toString())
            assertEquals(overrideDir, ConfigStore.defaultDirectory())

            System.clearProperty(ConfigStore.DATA_DIR_PROPERTY)
            val installedJar = dir.resolve("installazione").resolve("app").resolve("app-1.0.4.jar")
            Files.createDirectories(installedJar.parent)
            Files.createDirectories(dir.resolve("installazione").resolve("runtime"))
            assertTrue(ConfigStore.isInstalledLayout(installedJar))
            assertFalse(ConfigStore.isInstalledLayout(jar))
            assertEquals(
                dir.resolve("installazione").resolve("app").resolve("dati"),
                ConfigStore.portableDirectory(installedJar, dir)
            )
            // Con layout installato il default non è la cartella portabile, ma %APPDATA%\PresenzePro
            val roaming = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                ?.let { Path.of(it).resolve("PresenzePro") }
                ?: Path.of(System.getProperty("user.home"), "AppData", "Roaming", "PresenzePro")
            assertEquals(roaming, ConfigStore.directoryFor(installedJar, dir))
            assertEquals(dir.resolve("app").resolve("dati"), ConfigStore.directoryFor(jar, dir))
            assertEquals(dir.resolve("dati"), ConfigStore.directoryFor(null, dir))
        } finally {
            if (previous == null) System.clearProperty(ConfigStore.DATA_DIR_PROPERTY)
            else System.setProperty(ConfigStore.DATA_DIR_PROPERTY, previous)
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun storePersistsAtomicallyAndCreatesBackupBeforeImport() {
        val dir = Files.createTempDirectory("presenze-pc-test")
        try {
            val store = ConfigStore(dir, maxBackups = 3)
            val data = baseData()
            store.save(data)
            assertTrue(Files.exists(store.configFile))
            assertEquals("Studio Fit", store.load().settings.businessName)
            assertFalse(Files.exists(dir.resolve("configurazione.json.tmp")))

            val imported = data.copy(settings = data.settings.copy(businessName = "Nuovo nome"))
            val json = BackupService.exportJson(imported, setOf(BackupSection.SETTINGS))
            val inspection = store.inspectImport(json)
            assertTrue(inspection.canImport)
            val result = store.applyImport(inspection)
            assertNotNull(result.backupPath)
            assertTrue(Files.exists(java.nio.file.Path.of(result.backupPath!!)))
            assertEquals("Nuovo nome", store.load().settings.businessName)
            assertEquals(data.members.map { it.id to it.fullName }, store.load().members.map { it.id to it.fullName })
            val backupContent = Files.readString(java.nio.file.Path.of(result.backupPath!!))
            assertTrue(backupContent.contains("Studio Fit"))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun storeRejectsInvalidImportWithoutCreatingBackup() {
        val dir = Files.createTempDirectory("presenze-pc-test")
        try {
            val store = ConfigStore(dir)
            store.save(baseData())
            val bad = "{ non-json".toByteArray()
            assertFailsWith<IllegalArgumentException> { store.inspectImport(String(bad)) }
            assertEquals(0, store.listBackups().size)
            assertEquals("Studio Fit", store.load().settings.businessName)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun checkInRulesMatchMobileApp() {
        val data = baseData().let { d ->
            SubscriptionOps.sellMembership(
                d, d.members.single(), d.plans.single(), d.locations.single(),
                now().startOfDay(), 80.0, PaymentMethod.cash, "Test"
            ).first
        }
        val member = data.members.single()
        val location = data.locations.single()
        val (afterCheckIn, checkIn) = CheckInOps.checkIn(
            data, member, location, null, blockDuplicates = true, operatorName = "Reception"
        )
        assertEquals(9, afterCheckIn.memberships.single().creditsRemaining)
        assertEquals(location.id, checkIn.locationId)
        val duplicate = assertFailsWith<DomainException> {
            CheckInOps.checkIn(afterCheckIn, member, location, null, true, "Reception")
        }
        assertTrue(duplicate.message!!.contains("già registrato"))
        // Con blocco disattivato il secondo ingresso scala un altro credito.
        val (again, _) = CheckInOps.checkIn(afterCheckIn, member, location, null, false, "Reception")
        assertEquals(8, again.memberships.single().creditsRemaining)
    }

    @Test
    fun singleEntryGuestCreatesPaymentAndCheckIn() {
        val data = baseData()
        val location = data.locations.single()
        val (updated, checkIn) = CheckInOps.sellSingleEntry(
            data, null, "Ospite Mario", location, 12.0, PaymentMethod.cash, "Reception"
        )
        assertEquals(1, updated.payments.size)
        assertEquals("singleEntry", updated.payments.single().kind)
        assertEquals("Ospite Mario", checkIn.note)
        assertTrue(updated.payments.single().receiptNumber.startsWith("RIC-"))
        assertTrue(updated.audits.any { it.action == AuditActions.SINGLE_ENTRY })
    }

    @Test
    fun freezeExtendsExpiryOnUnfreeze() {
        val start = now().startOfDay().addDaysKeepingTime(-5)
        val data = baseData().let { d ->
            SubscriptionOps.sellMembership(
                d, d.members.single(), d.plans.single(), d.locations.single(),
                start, 80.0, PaymentMethod.cash, "Test", at = start
            ).first
        }
        val membership = data.memberships.single()
        val frozen = SubscriptionOps.freeze(data, membership, "Test", at = now().addDaysKeepingTime(-3))
        val unfrozen = SubscriptionOps.unfreeze(frozen, frozen.memberships.single(), "Test", at = now())
        assertEquals(membership.endDate!! + 3 * 24 * 3600 * 1000L, unfrozen.memberships.single().endDate)
    }

    @Test
    fun demoDataIsValidAndHasBookings() {
        val data = DemoData.seed()
        assertTrue(BackupService.validateReferences(data).isEmpty())
        assertEquals(2, data.locations.size)
        assertEquals(12, data.members.size)
        assertEquals(5, data.courses.size)
        assertTrue(data.sessions.isNotEmpty())
        assertTrue(data.bookings.isNotEmpty())
        assertTrue(data.checkIns.isNotEmpty())
        assertTrue(data.payments.isNotEmpty())
        val roundTrip = BackupService.inspect(BackupService.exportJson(data), StoreData())
        assertTrue(roundTrip.canImport, roundTrip.problems.toString())
    }

    @Test
    fun schedulingPreventsRoomAndInstructorConflictsAndManagesWaitlist() {
        val location = Location(name = "Sede")
        val room = Room(name = "Sala", capacity = 1, locationId = location.id)
        val instructor = com.presenzepro.pc.core.Instructor(firstName = "Marco", lastName = "Rossi")
        val course = com.presenzepro.pc.core.Course(
            name = "Yoga", locationId = location.id, roomId = room.id,
            instructorId = instructor.id, capacity = 1, weekday = 2, startHour = 18
        )
        val m1 = Member(firstName = "A", lastName = "Uno")
        val m2 = Member(firstName = "B", lastName = "Due")
        var data = StoreData(
            locations = listOf(location), rooms = listOf(room), instructors = listOf(instructor),
            courses = listOf(course), members = listOf(m1, m2)
        )
        val generated = SchedulingOps.generateSessions(data, course, 3, now())
        data = generated.first
        assertEquals(2, generated.second)
        val session = data.sessions.first()
        val conflict = SchedulingOps.conflicts(data, session.startDate, session.endDate, room.id, instructor.id)
        assertTrue(conflict.any { it.contains("Sala") })
        assertTrue(conflict.any { it.contains("Marco Rossi") })

        val booked1 = SchedulingOps.book(data, m1, session)
        data = booked1.first
        assertEquals(BookingStatus.confirmed, booked1.second.status)
        val booked2 = SchedulingOps.book(data, m2, session)
        data = booked2.first
        assertEquals(BookingStatus.waitlist, booked2.second.status)
        val cancelled = SchedulingOps.cancelBooking(data, booked1.second)
        assertEquals(BookingStatus.cancelled, cancelled.bookings.first { it.id == booked1.second.id }.status)
        assertEquals(BookingStatus.confirmed, cancelled.bookings.first { it.id == booked2.second.id }.status)
    }

    @Test
    fun reportingTotalsMatchPayments() {
        val data = DemoData.seed()
        val from = now().startOfDay().addDays(-30)
        val to = now().startOfDay().addDays(1)
        val total = Reporting.total(data.payments, from, to, null)
        assertTrue(total > 0)
        assertEquals(total, Reporting.methodTotals(data.payments, from, to, null).sumOf { it.amount }, 0.001)
        val (rangeFrom, rangeTo) = Reporting.rangePreset("Mese")
        assertTrue(rangeTo > rangeFrom)
    }

    @Test
    fun exportersProduceValidFiles() {
        val data = DemoData.seed()
        val csv = CsvExporter.payments(data, data.payments)
        assertTrue(csv.size > 3)
        assertTrue(String(csv, 3, csv.size - 3, Charsets.UTF_8).startsWith("Data;Ricevuta;Cliente"))
        val xlsx = ExcelExports.members(data)
        ZipInputStream(xlsx.inputStream()).use { zip ->
            val names = mutableListOf<String>()
            var entry = zip.nextEntry
            while (entry != null) { names.add(entry.name); entry = zip.nextEntry }
            assertTrue("[Content_Types].xml" in names)
            assertTrue("xl/worksheets/sheet1.xml" in names)
        }
        val courses = ExcelExports.courses(data, "instructor")
        assertTrue(courses.size > 100)
        val pdf = ReportExport.reportPdf(data, now().startOfDay().addDays(-30), now().startOfDay().addDays(1), null)
        assertEquals("%PDF-1.4", String(pdf, 0, 8, Charsets.ISO_8859_1))
        val text = String(pdf, Charsets.ISO_8859_1)
        assertTrue(text.contains("Report incassi"))
        assertTrue(text.trimEnd().endsWith("%%EOF"))
    }
}

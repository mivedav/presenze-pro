package com.presenzepro.app

import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.RoomEntity
import com.presenzepro.app.data.StaffUserEntity
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.StaffRole
import com.presenzepro.app.services.BackupSection
import com.presenzepro.app.services.BackupService
import com.presenzepro.app.services.CheckInService
import com.presenzepro.app.services.SubscriptionService
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupServiceTests {
    private lateinit var db: AppDatabase
    private lateinit var dao: AppDao

    @Before
    fun setUp() {
        db = TestSupport.makeDatabase()
        dao = db.dao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testExportImportRoundTrip() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        val room = RoomEntity(name = "Sala Yoga", capacity = 18, locationId = location.id)
        dao.upsertRoom(room)
        val member = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-1001")
        val plan = TestSupport.makeCreditsPlan(credits = 10, validityDays = 180)
        dao.upsertPlan(plan)
        val membership = SubscriptionService.sell(
            dao = dao,
            member = member,
            plan = plan,
            location = location,
            startDate = now().startOfDay(),
            price = 80.0,
            method = PaymentMethod.card,
            operatorName = "Test"
        )
        CheckInService.checkIn(
            dao = dao,
            member = member,
            location = location,
            membership = membership,
            blockDuplicates = true,
            operatorName = "Test"
        )
        val staff = StaffUserEntity(
            name = "Giulia Reception", role = StaffRole.receptionist, locationId = location.id
        )
        dao.upsertStaff(staff)

        val locationID = location.id
        val memberID = member.id
        val staffID = staff.id
        val data = BackupService.exportData(dao)
        assertTrue(data.size > 100)

        BackupService.clearAll(dao)
        assertEquals(0, dao.locations().size)
        assertEquals(0, dao.members().size)
        assertEquals(0, dao.payments().size)

        BackupService.importData(dao, data)

        val locations = dao.locations()
        val rooms = dao.rooms()
        val members = dao.members()
        val memberships = dao.memberships()
        val payments = dao.payments()
        val checkIns = dao.checkIns()
        val plans = dao.plans()
        val staffMembers = dao.staff()

        assertEquals(1, locations.size)
        assertEquals("Sede Centro", locations.first().name)
        assertEquals(1, rooms.count { it.locationId == locationID })
        assertEquals(1, members.size)
        assertEquals("T-1001", members.first().cardCode)
        assertEquals(1, plans.size)
        assertEquals(1, memberships.size)
        assertEquals(memberID, memberships.first().memberId)
        assertEquals(plan.id, memberships.first().planId)
        assertEquals(9, memberships.first().creditsRemaining)
        assertEquals(1, payments.size)
        assertEquals(80.0, payments.first().amount, 0.001)
        assertEquals(memberID, payments.first().memberId)
        assertEquals(1, checkIns.size)
        assertEquals(locationID, checkIns.first().locationId)
        assertEquals(1, staffMembers.size)
        assertEquals(staffID, staffMembers.first().id)
        assertEquals(StaffRole.receptionist, staffMembers.first().role)
    }

    @Test
    fun testImportInvalidDataThrowsWithoutDeletingExistingData() = runBlocking {
        TestSupport.makeLocation(dao, name = "Sede Esistente")

        try {
            BackupService.importData(dao, "non-json".toByteArray(Charsets.UTF_8))
            fail("Atteso errore di import")
        } catch (_: Exception) {
            // atteso
        }
        assertEquals(1, dao.locations().size)
    }

    @Test
    fun testConfigurationExportPreviewAndAtomicReplace() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-2001")
        val settings = AppSettings(
            businessName = "Studio Fit",
            operatorName = "Giulia",
            leadDays = 10,
            lowCreditThreshold = 3,
            blockDuplicateCheckIn = false,
            selectedLocationId = location.id
        )
        val bytes = BackupService.exportData(dao, settings)
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        assertEquals(3, root.getInt("version"))
        assertEquals("Studio Fit", root.getJSONObject("settings").getString("businessName"))
        assertEquals(location.id, root.getJSONObject("settings").getString("selectedLocationID"))

        val preview = BackupService.preview(bytes)
        assertEquals(3, preview.version)
        assertEquals(1, preview.locations)
        assertEquals(1, preview.members)
        assertTrue(preview.hasSettings)
        assertEquals(2, preview.totalRecords)
        assertTrue(preview.summaryText().contains("Importandola verranno sostituiti"))

        // Dati aggiunti dopo l'export: la preview non deve toccarli, l'import deve sostituirli.
        TestSupport.makeLocation(dao, name = "Sede Vecchia")
        TestSupport.makeMember(dao, first = "Vecchio", last = "Iscritto", cardCode = "OLD")
        BackupService.preview(bytes)
        assertEquals(2, dao.locations().size)
        assertEquals(2, dao.members().size)

        val result = BackupService.importData(dao, bytes)
        assertEquals(setOf(location.id), result.locationIds)
        assertEquals("Studio Fit", result.settings?.businessName)
        assertEquals("Giulia", result.settings?.operatorName)
        assertEquals(10, result.settings?.leadDays)
        assertEquals(3, result.settings?.lowCreditThreshold)
        assertFalse(result.settings?.blockDuplicateCheckIn ?: true)
        assertEquals(location.id, result.settings?.selectedLocationId)
        assertEquals(1, dao.locations().size)
        assertEquals("Sede Centro", dao.locations().single().name)
        assertEquals(1, dao.members().size)
        assertEquals("T-2001", dao.members().single().cardCode)
    }

    @Test
    fun testVersion1ConfigurationRemainsImportableWithoutSettings() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede v1")
        val root = JSONObject(BackupService.exportJson(dao, AppSettings(businessName = "Non trasferire")))
        root.put("version", 1)
        root.remove("settings")

        val result = BackupService.importJson(dao, root.toString())
        assertNull(result.settings)
        assertEquals(setOf(location.id), result.locationIds)
        assertEquals("Sede v1", dao.locations().single().name)
    }

    @Test
    fun testFutureVersionRejectedWithoutTouchingData() = runBlocking {
        TestSupport.makeLocation(dao, name = "Sede Esistente")
        try {
            BackupService.importData(dao, """{"version": 99, "locations": []}""".toByteArray(Charsets.UTF_8))
            fail("Atteso errore per versione futura")
        } catch (_: IllegalArgumentException) {
            // atteso
        }
        assertEquals("Sede Esistente", dao.locations().single().name)
    }

    @Test
    fun testVersion2FileRemainsImportableAsFullConfiguration() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede v2")
        val root = JSONObject(BackupService.exportJson(dao))
        root.put("version", 2)
        root.remove("includedSections")
        root.remove("settings")

        val result = BackupService.importJson(dao, root.toString())
        assertEquals(BackupSection.ALL, result.sections)
        assertEquals(setOf(location.id), result.locationIds)
        assertEquals("Sede v2", dao.locations().single().name)
    }

    @Test
    fun testSelectiveExportAndImportLeavesOtherSectionsUntouched() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede PC")
        val exportedMember = TestSupport.makeMember(dao, first = "Anna", last = "PC", cardCode = "PC-1")
        val localMember = TestSupport.makeMember(dao, first = "Luca", last = "Telefono", cardCode = "TEL-1")
        val plan = TestSupport.makeCreditsPlan(credits = 10, validityDays = 180)
        dao.upsertPlan(plan)
        val settings = AppSettings(
            businessName = "Solo PC", operatorName = "Giulia", leadDays = 12,
            lowCreditThreshold = 4, blockDuplicateCheckIn = false, selectedLocationId = location.id
        )
        val bytes = BackupService.exportData(
            dao, settings, setOf(BackupSection.SETTINGS, BackupSection.MEMBERS)
        )
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        assertTrue(root.has("members"))
        assertTrue(root.has("settings"))
        assertFalse(root.has("locations"))
        assertFalse(root.has("memberships"))

        val preview = BackupService.preview(bytes)
        assertTrue(preview.isPartial)
        assertEquals(setOf(BackupSection.SETTINGS, BackupSection.MEMBERS), preview.sections)
        assertEquals(2, preview.members)
        assertTrue(preview.summaryText().contains("sostituite solo le sezioni incluse"))

        // Sul telefono esiste un abbonamento collegato a un iscritto incluso nel file:
        // solo Iscritti e Impostazioni vengono sostituiti, abbonamenti e sedi restano intatti.
        val membership = SubscriptionService.sell(
            dao = dao, member = exportedMember, plan = plan, location = location,
            startDate = now().startOfDay(), price = 60.0,
            method = PaymentMethod.cash, operatorName = "Test"
        )
        val result = BackupService.importData(dao, bytes)
        assertEquals(setOf(BackupSection.SETTINGS, BackupSection.MEMBERS), result.sections)
        assertEquals(setOf(exportedMember.id, localMember.id), dao.members().map { it.id }.toSet())
        assertEquals(1, dao.memberships().size)
        assertEquals(membership.id, dao.memberships().single().id)
        assertEquals("Solo PC", result.settings?.businessName)
        assertEquals(location.id, result.settings?.selectedLocationId)
        assertEquals("Sede PC", dao.locations().single().name)
    }

    @Test
    fun testPartialImportRejectsMissingReferencedSectionsWithoutChangingData() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Locale")
        val plan = TestSupport.makeCreditsPlan(credits = 10, validityDays = 180)
        dao.upsertPlan(plan)
        val member = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi")
        val membership = SubscriptionService.sell(
            dao = dao, member = member, plan = plan, location = location,
            startDate = now().startOfDay(), price = 80.0,
            method = PaymentMethod.card, operatorName = "Test"
        )
        val bytes = BackupService.exportData(dao, sections = setOf(BackupSection.MEMBERSHIPS))
        // Sul dispositivo non esistono né l'iscritto né il piano referenziati.
        dao.clearMemberships()
        dao.clearMembers()
        dao.clearPlans()
        try {
            BackupService.importData(dao, bytes)
            fail("Atteso errore per riferimenti mancanti")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("riferimenti mancanti"))
        }
        assertEquals(0, dao.memberships().size)
        assertEquals(1, dao.locations().size)
        assertEquals(0, dao.plans().size)
        assertEquals(member.id, member.id)
    }

    @Test
    fun testImportedSettingsAreValidatedAgainstLocations() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        val root = JSONObject(BackupService.exportJson(dao, AppSettings(selectedLocationId = location.id)))
        val settings = root.getJSONObject("settings")
        settings.put("selectedLocationID", "sede-inesistente")
        settings.put("leadDays", 99)
        settings.put("lowCreditThreshold", -4)
        settings.put("operatorName", "  ")

        val result = BackupService.importJson(dao, root.toString())
        assertNull(result.settings?.selectedLocationId)
        assertEquals(30, result.settings?.leadDays)
        assertEquals(0, result.settings?.lowCreditThreshold)
        assertEquals("Titolare", result.settings?.operatorName)
        assertEquals(1, dao.locations().size)
    }
}

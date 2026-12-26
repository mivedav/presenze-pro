package com.presenzepro.app

import com.presenzepro.app.core.now
import com.presenzepro.app.core.startOfDay
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AppDatabase
import com.presenzepro.app.data.CheckInEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.MembershipEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.AuditActions
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.PlanType
import com.presenzepro.app.services.MemberExcelService
import com.presenzepro.app.services.MemberImportException
import com.presenzepro.app.services.XlsxCell
import com.presenzepro.app.services.XlsxReader
import com.presenzepro.app.services.XlsxSheet
import com.presenzepro.app.services.XlsxWriter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MemberExcelServiceTests {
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

    private fun workbook(vararg rows: List<String>): ByteArray {
        val sheetRows = rows.map { row -> row.map { XlsxCell.text(it) } }
        return XlsxWriter.write(listOf(XlsxSheet(MemberExcelService.SHEET_MEMBERS, sheetRows)))
    }

    @Test
    fun testExportContainsAllSheetsAndDetails() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        val member = TestSupport.makeMember(dao, first = "Anna", last = "Bianchi", cardCode = "T-1001")
        dao.upsertMember(
            member.copy(
                phone = "3331234567",
                email = "anna@example.it",
                allowedLocationIDs = listOf(location.id),
                gdprConsent = true,
                notes = "Nota prova"
            )
        )
        val plan = TestSupport.makeCreditsPlan(credits = 10, validityDays = 180)
        dao.upsertPlan(plan)
        val start = now().startOfDay()
        val membership = MembershipEntity(
            memberId = member.id,
            planId = plan.id,
            startDate = start,
            endDate = start + 10L * 24 * 3600 * 1000,
            creditsRemaining = 7,
            pricePaid = 80.0,
            purchasedAtLocationId = location.id
        )
        dao.upsertMembership(membership)
        dao.upsertCheckIn(CheckInEntity(date = start + 3600_000, memberId = member.id, locationId = location.id, amountPaid = 0.0))
        dao.upsertCheckIn(CheckInEntity(date = start - 40L * 24 * 3600 * 1000, memberId = member.id, locationId = location.id, kind = com.presenzepro.app.domain.CheckInKind.singleEntry, amountPaid = 12.0))
        dao.upsertPayment(PaymentEntity(date = start, amount = 80.0, method = PaymentMethod.card, memberId = member.id, membershipId = membership.id, locationId = location.id, receiptNumber = "R-1"))

        val bytes = MemberExcelService.export(dao, at = start + 3600_000 * 2)
        val sheets = XlsxReader.read(bytes)
        assertEquals(listOf("Iscritti", "Abbonamenti", "Accessi", "Pagamenti"), sheets.map { it.name })
        val header = sheets[0].rows[0]
        assertEquals(MemberExcelService.MEMBER_HEADERS, header)
        val row = sheets[0].rows[1]
        fun col(name: String): String = row[header.indexOf(name)]
        assertEquals("Anna", col("Nome"))
        assertEquals("Bianchi", col("Cognome"))
        assertEquals("T-1001", col("Codice tessera"))
        assertEquals("Attivo", col("Stato iscritto"))
        assertEquals("Sede Centro", col("Sedi abilitate"))
        assertEquals("Sì", col("Consenso privacy"))
        assertEquals("No", col("Consenso marketing"))
        assertEquals("Pacchetto 10", col("Abbonamento attivo"))
        assertEquals("A ingressi", col("Tipo piano"))
        assertEquals("7", col("Crediti residui"))
        assertEquals("10", col("Crediti inclusi"))
        assertEquals("80", col("Prezzo abbonamento attivo"))
        assertEquals("2", col("Accessi totali"))
        assertEquals("1", col("Accessi ultimi 30 giorni"))
        assertEquals("80", col("Totale pagato"))
        // foglio accessi e pagamenti
        assertEquals(3, sheets[2].rows.size)
        assertEquals(2, sheets[3].rows.size)
        assertEquals("R-1", sheets[3].rows[1][8])
    }

    @Test
    fun testImportCreatesMemberPlanAndMembershipAndLogsAudit() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Nord")
        val bytes = workbook(
            listOf("Nome", "Cognome", "Email", "Codice tessera", "Sedi abilitate", "Consenso privacy", "Abbonamento attivo", "Tipo piano", "Crediti residui", "Crediti inclusi", "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Prezzo abbonamento attivo"),
            listOf("Luca", "Verdi", "luca@example.it", "T-2001", "Sede Nord", "Sì", "Pacchetto 12", "A ingressi", "9", "12", "01/01/2026", "31/12/2026", "90,50")
        )
        val result = MemberExcelService.import(dao, bytes, actor = "Reception", at = now())
        assertEquals(1, result.createdMembers)
        assertEquals(0, result.updatedMembers)
        assertEquals(1, result.createdMemberships)
        assertEquals(1, result.createdPlans)

        val members = dao.members()
        assertEquals(1, members.size)
        val member = members[0]
        assertEquals("Luca", member.firstName)
        assertEquals("T-2001", member.cardCode)
        assertEquals(listOf(location.id), member.allowedLocationIDs)
        assertTrue(member.gdprConsent)

        val plans = dao.plans()
        assertEquals(1, plans.size)
        assertEquals("Pacchetto 12", plans[0].name)
        assertEquals(PlanType.credits, plans[0].type)
        assertEquals(12, plans[0].credits)
        assertEquals(90.5, plans[0].price, 0.001)

        val memberships = dao.memberships()
        assertEquals(1, memberships.size)
        assertEquals(member.id, memberships[0].memberId)
        assertEquals(plans[0].id, memberships[0].planId)
        assertEquals(9, memberships[0].creditsRemaining)
        assertEquals(90.5, memberships[0].pricePaid, 0.001)
        assertNotNull(memberships[0].endDate)

        assertTrue(dao.audits().any { it.action == AuditActions.EXCEL_IMPORT && it.actor == "Reception" })
    }

    @Test
    fun testImportUpdatesExistingAndIsIdempotent() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        val member = TestSupport.makeMember(dao, first = "Mario", last = "Rossi", cardCode = "T-0001")
        val plan = TestSupport.makeTimePlan()
        dao.upsertPlan(plan)
        val start = now().startOfDay()
        val existing = MembershipEntity(
            memberId = member.id,
            planId = plan.id,
            startDate = start,
            endDate = start + 60L * 24 * 3600 * 1000,
            pricePaid = 60.0,
            createdAt = start
        )
        dao.upsertMembership(existing)

        val header = listOf("Nome", "Cognome", "Telefono", "Codice tessera", "Sedi abilitate", "Abbonamento attivo", "Tipo piano", "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Prezzo abbonamento attivo")
        val dateText = com.presenzepro.app.core.Fmt.shortDate(start)
        val bytes = workbook(
            header,
            listOf("Mario", "Rossi", "3490000000", "T-0001", "Sede Centro", "Mensile", "A tempo", dateText, "30/01/2027", "70")
        )
        val first = MemberExcelService.import(dao, bytes, at = now())
        assertEquals(0, first.createdMembers)
        assertEquals(1, first.updatedMembers)
        assertEquals(0, first.createdMemberships)
        assertEquals(1, first.updatedMemberships)

        val updatedMember = dao.members().single()
        assertEquals("3490000000", updatedMember.phone)
        assertEquals(listOf(location.id), updatedMember.allowedLocationIDs)
        val updatedMembership = dao.memberships().single()
        assertEquals(70.0, updatedMembership.pricePaid, 0.001)
        assertEquals(1, dao.memberships().size)

        val second = MemberExcelService.import(dao, bytes, at = now())
        assertEquals(second.summary, 1, second.updatedMembers)
        assertEquals(1, second.updatedMemberships)
        assertEquals(1, dao.members().size)
        assertEquals(1, dao.memberships().size)
        assertEquals(1, dao.plans().size)
    }

    @Test
    fun testImportExportRoundTripUpdatesWithoutDuplicates() = runBlocking {
        val location = TestSupport.makeLocation(dao, name = "Sede Centro")
        val member = TestSupport.makeMember(dao, first = "Giulia", last = "Neri", cardCode = "T-3001")
        val plan = TestSupport.makeCreditsPlan()
        dao.upsertPlan(plan)
        dao.upsertMembership(
            MembershipEntity(
                memberId = member.id,
                planId = plan.id,
                startDate = now().startOfDay(),
                endDate = now().startOfDay() + 30L * 24 * 3600 * 1000,
                creditsRemaining = 3,
                pricePaid = 50.0,
                purchasedAtLocationId = location.id
            )
        )
        val exported = MemberExcelService.export(dao, at = now())
        val result = MemberExcelService.import(dao, exported, at = now())
        assertEquals(0, result.createdMembers)
        assertEquals(1, result.updatedMembers)
        assertEquals(1, result.updatedMemberships)
        assertEquals(1, dao.members().size)
        assertEquals(1, dao.memberships().size)
        assertEquals(3, dao.memberships().single().creditsRemaining)
        assertEquals("T-3001", dao.members().single().cardCode)
    }

    @Test
    fun testImportMatchesByTaxCodeOrEmailAndGeneratesCardCode() = runBlocking {
        val existing = MemberEntity(
            firstName = "Elena",
            lastName = "Greco",
            email = "elena@example.it",
            taxCode = "RSSMRA80A01H501U",
            cardCode = "T-4001"
        )
        dao.upsertMember(existing)
        val bytes = workbook(
            listOf("Nome", "Cognome", "Email", "Codice fiscale", "Codice tessera", "Stato iscritto"),
            listOf("Elena", "Greco", "elena@example.it", "", "", "Sospeso"),
            listOf("Nuovo", "Iscritto", "nuovo@example.it", "VRDGPP90A01H501X", "", "Attivo")
        )
        val result = MemberExcelService.import(dao, bytes, at = now())
        assertEquals(1, result.createdMembers)
        assertEquals(1, result.updatedMembers)
        val members = dao.members().associateBy { it.email }
        assertEquals(false, members["elena@example.it"]!!.isActive)
        assertEquals("T-4001", members["elena@example.it"]!!.cardCode)
        val created = members["nuovo@example.it"]!!
        assertTrue(created.cardCode.startsWith("T-"))
        assertTrue(created.isActive)
    }

    @Test
    fun testImportIsAtomicWhenAnyRowIsInvalid() = runBlocking {
        val bytes = workbook(
            listOf("Nome", "Cognome", "Codice tessera", "Sedi abilitate", "Data di nascita", "Abbonamento attivo"),
            listOf("Valido", "Iscritto", "T-5001", "", "01/01/1990", ""),
            listOf("Rotto", "Dati", "T-5002", "Sede Inesistente", "data sbagliata", "Piano Nuovo")
        )
        try {
            MemberExcelService.import(dao, bytes, at = now())
            fail("Atteso MemberImportException")
        } catch (e: MemberImportException) {
            assertTrue(e.errors.any { it.contains("Riga 3") && it.contains("Sede Inesistente") })
            assertTrue(e.errors.any { it.contains("data di nascita") })
        }
        assertEquals(0, dao.members().size)
        assertEquals(0, dao.plans().size)
        assertEquals(0, dao.memberships().size)
    }

    @Test
    fun testImportRejectsDuplicateCardsAndMissingNames() = runBlocking {
        TestSupport.makeMember(dao, first = "Esistente", last = "Uno", cardCode = "T-6001")
        dao.upsertMember(
            MemberEntity(
                firstName = "Altro",
                lastName = "Iscritto",
                email = "altro@example.it",
                cardCode = "T-6009"
            )
        )
        val bytes = workbook(
            listOf("Nome", "Cognome", "Email", "Codice tessera"),
            listOf("", "SenzaNome", "", "T-6002"),
            listOf("Altro", "Iscritto", "altro@example.it", "T-6001"),
            listOf("Doppio", "Uno", "", "T-6003"),
            listOf("Doppio", "Due", "", "T-6003")
        )
        try {
            MemberExcelService.import(dao, bytes, at = now())
            fail("Atteso MemberImportException")
        } catch (e: MemberImportException) {
            assertTrue(e.errors.any { it.contains("Riga 2") && it.contains("nome") })
            assertTrue(e.errors.any { it.contains("Riga 5") && it.contains("duplicato") })
        }
        assertEquals(2, dao.members().size)
    }

    @Test
    fun testImportInvalidHeadersFails() = runBlocking {
        val bytes = workbook(listOf("Colonna", "Altra"), listOf("a", "b"))
        try {
            MemberExcelService.import(dao, bytes, at = now())
            fail("Atteso MemberImportException")
        } catch (e: MemberImportException) {
            assertTrue(e.errors.single().contains("Nome") && e.errors.single().contains("Cognome"))
        }
    }
}

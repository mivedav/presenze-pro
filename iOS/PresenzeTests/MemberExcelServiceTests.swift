import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class MemberExcelServiceTests: XCTestCase {
    private var context: ModelContext!

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    private func workbook(_ rows: [[String]]) throws -> Data {
        let sheetRows = rows.map { row in row.map { XlsxCell.text($0) } }
        return try XlsxWriter.write(sheets: [
            XlsxSheet(name: MemberExcelService.sheetMembers, rows: sheetRows)
        ])
    }

    func testExportContainsAllSheetsAndDetails() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        let member = TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-1001", context: context)
        member.phone = "3331234567"
        member.email = "anna@example.it"
        member.allowedLocationIDs = [location.id]
        member.gdprConsent = true
        member.notes = "Nota prova"
        let plan = TestSupport.makeCreditsPlan(credits: 10, validityDays: 180)
        context.insert(plan)
        let start = Date.now.startOfDay
        let end = start.addingTimeInterval(10 * 86_400)
        let membership = Membership(
            member: member,
            plan: plan,
            startDate: start,
            endDate: end,
            creditsRemaining: 7,
            pricePaid: 80.0,
            purchasedAtLocationID: location.id
        )
        context.insert(membership)
        let recentCheckIn = CheckIn(date: start.addingTimeInterval(3_600), kind: .membership, member: member, locationID: location.id, amountPaid: 0)
        context.insert(recentCheckIn)
        let oldCheckIn = CheckIn(
            date: start.addingTimeInterval(-40 * 86_400),
            kind: .singleEntry,
            member: member,
            locationID: location.id,
            amountPaid: 12.0
        )
        context.insert(oldCheckIn)
        let payment = Payment(
            date: start,
            amount: 80.0,
            method: .card,
            member: member,
            membership: membership,
            locationID: location.id,
            receiptNumber: "R-1"
        )
        context.insert(payment)
        try context.save()

        let bytes = try MemberExcelService.export(context: context, at: start.addingTimeInterval(7_200))
        let sheets = try XlsxReader.read(bytes)
        XCTAssertEqual(sheets.map(\.name), ["Iscritti", "Abbonamenti", "Accessi", "Pagamenti"])
        let header = sheets[0].rows[0]
        XCTAssertEqual(header, MemberExcelService.memberHeaders)
        let row = sheets[0].rows[1]
        func col(_ name: String) -> String {
            row[header.firstIndex(of: name) ?? 0]
        }
        XCTAssertEqual(col("Nome"), "Anna")
        XCTAssertEqual(col("Cognome"), "Bianchi")
        XCTAssertEqual(col("Codice tessera"), "T-1001")
        XCTAssertEqual(col("Stato iscritto"), "Attivo")
        XCTAssertEqual(col("Sedi abilitate"), "Sede Centro")
        XCTAssertEqual(col("Consenso privacy"), "Sì")
        XCTAssertEqual(col("Consenso marketing"), "No")
        XCTAssertEqual(col("Abbonamento attivo"), "Pacchetto 10")
        XCTAssertEqual(col("Tipo piano"), "A ingressi")
        XCTAssertEqual(col("Crediti residui"), "7")
        XCTAssertEqual(col("Crediti inclusi"), "10")
        XCTAssertEqual(col("Prezzo abbonamento attivo"), "80")
        XCTAssertEqual(col("Accessi totali"), "2")
        XCTAssertEqual(col("Accessi ultimi 30 giorni"), "1")
        XCTAssertEqual(col("Totale pagato"), "80")
        XCTAssertEqual(sheets[2].rows.count, 3)
        XCTAssertEqual(sheets[3].rows.count, 2)
        XCTAssertEqual(sheets[3].rows[1][8], "R-1")
    }

    func testImportCreatesMemberPlanAndMembershipAndLogsAudit() throws {
        let location = TestSupport.makeLocation(name: "Sede Nord", context: context)
        try context.save()
        let bytes = try workbook([
            ["Nome", "Cognome", "Email", "Codice tessera", "Sedi abilitate", "Consenso privacy", "Abbonamento attivo", "Tipo piano", "Crediti residui", "Crediti inclusi", "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Prezzo abbonamento attivo"],
            ["Luca", "Verdi", "luca@example.it", "T-2001", "Sede Nord", "Sì", "Pacchetto 12", "A ingressi", "9", "12", "01/01/2026", "31/12/2026", "90,50"]
        ])
        let result = try MemberExcelService.`import`(data: bytes, actor: "Reception", at: .now, context: context)
        XCTAssertEqual(result.createdMembers, 1)
        XCTAssertEqual(result.updatedMembers, 0)
        XCTAssertEqual(result.createdMemberships, 1)
        XCTAssertEqual(result.updatedMemberships, 0)
        XCTAssertEqual(result.createdPlans, 1)

        let members = try context.fetch(FetchDescriptor<Member>())
        XCTAssertEqual(members.count, 1)
        let member = try XCTUnwrap(members.first)
        XCTAssertEqual(member.firstName, "Luca")
        XCTAssertEqual(member.cardCode, "T-2001")
        XCTAssertEqual(member.allowedLocationIDs, [location.id])
        XCTAssertTrue(member.gdprConsent)

        let plans = try context.fetch(FetchDescriptor<MembershipPlan>())
        XCTAssertEqual(plans.count, 1)
        let plan = try XCTUnwrap(plans.first)
        XCTAssertEqual(plan.name, "Pacchetto 12")
        XCTAssertEqual(plan.type, .credits)
        XCTAssertEqual(plan.credits, 12)
        XCTAssertEqual(plan.price, 90.5, accuracy: 0.001)

        let memberships = try context.fetch(FetchDescriptor<Membership>())
        XCTAssertEqual(memberships.count, 1)
        let membership = try XCTUnwrap(memberships.first)
        XCTAssertEqual(membership.member?.id, member.id)
        XCTAssertEqual(membership.plan?.id, plan.id)
        XCTAssertEqual(membership.creditsRemaining, 9)
        XCTAssertEqual(membership.pricePaid, 90.5, accuracy: 0.001)
        XCTAssertNotNil(membership.endDate)

        let audits = try context.fetch(FetchDescriptor<AuditLog>())
        XCTAssertTrue(audits.contains { $0.action == "Importazione Excel" && $0.actor == "Reception" })
    }

    func testImportUpdatesExistingAndIsIdempotent() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        let member = TestSupport.makeMember(first: "Mario", last: "Rossi", cardCode: "T-0001", context: context)
        let plan = TestSupport.makeTimePlan()
        context.insert(plan)
        let start = Date.now.startOfDay
        let existing = Membership(
            member: member,
            plan: plan,
            startDate: start,
            endDate: start.addingTimeInterval(60 * 86_400),
            pricePaid: 60.0,
            createdAt: start
        )
        context.insert(existing)
        try context.save()

        let dateText = start.shortDate
        let bytes = try workbook([
            ["Nome", "Cognome", "Telefono", "Codice tessera", "Sedi abilitate", "Abbonamento attivo", "Tipo piano", "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Prezzo abbonamento attivo"],
            ["Mario", "Rossi", "3490000000", "T-0001", "Sede Centro", "Mensile", "A tempo", dateText, "30/01/2027", "70"]
        ])
        let first = try MemberExcelService.`import`(data: bytes, at: .now, context: context)
        XCTAssertEqual(first.createdMembers, 0)
        XCTAssertEqual(first.updatedMembers, 1)
        XCTAssertEqual(first.createdMemberships, 0)
        XCTAssertEqual(first.updatedMemberships, 1)

        let updatedMember = try XCTUnwrap(try context.fetch(FetchDescriptor<Member>()).first)
        XCTAssertEqual(updatedMember.phone, "3490000000")
        XCTAssertEqual(updatedMember.allowedLocationIDs, [location.id])
        let updatedMembership = try XCTUnwrap(try context.fetch(FetchDescriptor<Membership>()).first)
        XCTAssertEqual(updatedMembership.pricePaid, 70.0, accuracy: 0.001)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Membership>()).count, 1)

        let second = try MemberExcelService.`import`(data: bytes, at: .now, context: context)
        XCTAssertEqual(second.updatedMembers, 1)
        XCTAssertEqual(second.updatedMemberships, 1)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 1)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Membership>()).count, 1)
        XCTAssertEqual(try context.fetch(FetchDescriptor<MembershipPlan>()).count, 1)
    }

    func testImportExportRoundTripUpdatesWithoutDuplicates() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        let member = TestSupport.makeMember(first: "Giulia", last: "Neri", cardCode: "T-3001", context: context)
        let plan = TestSupport.makeCreditsPlan()
        context.insert(plan)
        let start = Date.now.startOfDay
        let membership = Membership(
            member: member,
            plan: plan,
            startDate: start,
            endDate: start.addingTimeInterval(30 * 86_400),
            creditsRemaining: 3,
            pricePaid: 50.0,
            purchasedAtLocationID: location.id
        )
        context.insert(membership)
        try context.save()

        let exported = try MemberExcelService.export(context: context, at: .now)
        let result = try MemberExcelService.`import`(data: exported, at: .now, context: context)
        XCTAssertEqual(result.createdMembers, 0)
        XCTAssertEqual(result.updatedMembers, 1)
        XCTAssertEqual(result.updatedMemberships, 1)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 1)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Membership>()).count, 1)
        let roundTripped = try XCTUnwrap(try context.fetch(FetchDescriptor<Membership>()).first)
        XCTAssertEqual(roundTripped.creditsRemaining, 3)
        let roundTrippedMember = try XCTUnwrap(try context.fetch(FetchDescriptor<Member>()).first)
        XCTAssertEqual(roundTrippedMember.cardCode, "T-3001")
    }

    func testImportMatchesByTaxCodeOrEmailAndGeneratesCardCode() throws {
        let existing = Member(
            firstName: "Elena",
            lastName: "Greco",
            email: "elena@example.it",
            taxCode: "RSSMRA80A01H501U",
            cardCode: "T-4001"
        )
        context.insert(existing)
        try context.save()
        let bytes = try workbook([
            ["Nome", "Cognome", "Email", "Codice fiscale", "Codice tessera", "Stato iscritto"],
            ["Elena", "Greco", "elena@example.it", "", "", "Sospeso"],
            ["Nuovo", "Iscritto", "nuovo@example.it", "VRDGPP90A01H501X", "", "Attivo"]
        ])
        let result = try MemberExcelService.`import`(data: bytes, at: .now, context: context)
        XCTAssertEqual(result.createdMembers, 1)
        XCTAssertEqual(result.updatedMembers, 1)
        let members = try context.fetch(FetchDescriptor<Member>())
        let byEmail = Dictionary(uniqueKeysWithValues: members.map { ($0.email, $0) })
        let elena = try XCTUnwrap(byEmail["elena@example.it"])
        XCTAssertFalse(elena.isActive)
        XCTAssertEqual(elena.cardCode, "T-4001")
        let created = try XCTUnwrap(byEmail["nuovo@example.it"])
        XCTAssertTrue(created.cardCode.hasPrefix("T-"))
        XCTAssertTrue(created.isActive)
    }

    func testImportIsAtomicWhenAnyRowIsInvalid() throws {
        let bytes = try workbook([
            ["Nome", "Cognome", "Codice tessera", "Sedi abilitate", "Data di nascita", "Abbonamento attivo"],
            ["Valido", "Iscritto", "T-5001", "", "01/01/1990", ""],
            ["Rotto", "Dati", "T-5002", "Sede Inesistente", "data sbagliata", "Piano Nuovo"]
        ])
        XCTAssertThrowsError(try MemberExcelService.`import`(data: bytes, at: .now, context: context)) { error in
            guard let importError = error as? MemberImportError else {
                XCTFail("Atteso MemberImportError")
                return
            }
            XCTAssertTrue(importError.errors.contains { $0.contains("Riga 3") && $0.contains("Sede Inesistente") })
            XCTAssertTrue(importError.errors.contains { $0.contains("data di nascita") })
        }
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<MembershipPlan>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Membership>()).count, 0)
    }

    func testImportRejectsDuplicateCardsAndMissingNames() throws {
        _ = TestSupport.makeMember(first: "Esistente", last: "Uno", cardCode: "T-6001", context: context)
        let other = Member(
            firstName: "Altro",
            lastName: "Iscritto",
            email: "altro@example.it",
            cardCode: "T-6009"
        )
        context.insert(other)
        try context.save()
        let bytes = try workbook([
            ["Nome", "Cognome", "Email", "Codice tessera"],
            ["", "SenzaNome", "", "T-6002"],
            ["Altro", "Iscritto", "altro@example.it", "T-6001"],
            ["Doppio", "Uno", "", "T-6003"],
            ["Doppio", "Due", "", "T-6003"]
        ])
        XCTAssertThrowsError(try MemberExcelService.`import`(data: bytes, at: .now, context: context)) { error in
            guard let importError = error as? MemberImportError else {
                XCTFail("Atteso MemberImportError")
                return
            }
            XCTAssertTrue(importError.errors.contains { $0.contains("Riga 2") && $0.contains("nome") })
            XCTAssertTrue(importError.errors.contains { $0.contains("Riga 5") && $0.contains("duplicato") })
        }
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 2)
    }

    func testImportInvalidHeadersFails() throws {
        let bytes = try workbook([
            ["Colonna", "Altra"],
            ["a", "b"]
        ])
        XCTAssertThrowsError(try MemberExcelService.`import`(data: bytes, at: .now, context: context)) { error in
            guard let importError = error as? MemberImportError else {
                XCTFail("Atteso MemberImportError")
                return
            }
            XCTAssertEqual(importError.errors.count, 1)
            XCTAssertTrue(importError.errors[0].contains("Nome") && importError.errors[0].contains("Cognome"))
        }
    }
}

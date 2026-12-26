import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class BackupServiceTests: XCTestCase {
    private var context: ModelContext!

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    func testExportImportRoundTrip() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        let room = Room(name: "Sala Yoga", capacity: 18, location: location)
        context.insert(room)
        let member = TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-1001", context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 10, validityDays: 180)
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 80,
            method: .card,
            operatorName: "Test",
            context: context
        )
        _ = try CheckInService.checkIn(
            member: member,
            location: location,
            membership: membership,
            blockDuplicates: true,
            operatorName: "Test",
            context: context
        )
        let staff = StaffUser(name: "Giulia Reception", role: .receptionist, locationID: location.id)
        context.insert(staff)
        try context.save()

        let locationID = location.id
        let memberID = member.id
        let staffID = staff.id
        let data = try BackupService.exportData(context: context)
        XCTAssertGreaterThan(data.count, 100)

        try BackupService.clearAll(context: context)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Payment>()).count, 0)

        try BackupService.importData(data, context: context)

        let locations = try context.fetch(FetchDescriptor<Location>())
        let members = try context.fetch(FetchDescriptor<Member>())
        let memberships = try context.fetch(FetchDescriptor<Membership>())
        let payments = try context.fetch(FetchDescriptor<Payment>())
        let checkIns = try context.fetch(FetchDescriptor<CheckIn>())
        let plans = try context.fetch(FetchDescriptor<MembershipPlan>())
        let staffMembers = try context.fetch(FetchDescriptor<StaffUser>())

        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.name, "Sede Centro")
        XCTAssertEqual(locations.first?.rooms.count, 1)
        XCTAssertEqual(members.count, 1)
        XCTAssertEqual(members.first?.cardCode, "T-1001")
        XCTAssertEqual(plans.count, 1)
        XCTAssertEqual(memberships.count, 1)
        XCTAssertEqual(memberships.first?.member?.id, memberID)
        XCTAssertEqual(memberships.first?.plan?.name, plan.name)
        XCTAssertEqual(memberships.first?.creditsRemaining, 9)
        XCTAssertEqual(payments.count, 1)
        XCTAssertEqual(payments.first?.amount, 80)
        XCTAssertEqual(payments.first?.member?.id, memberID)
        XCTAssertEqual(checkIns.count, 1)
        XCTAssertEqual(checkIns.first?.locationID, locationID)
        XCTAssertEqual(staffMembers.count, 1)
        XCTAssertEqual(staffMembers.first?.id, staffID)
        XCTAssertEqual(staffMembers.first?.role, .receptionist)
    }

    func testImportInvalidDataThrowsWithoutDeletingExistingData() throws {
        _ = TestSupport.makeLocation(name: "Sede Esistente", context: context)
        try context.save()

        let invalid = Data("non-json".utf8)
        XCTAssertThrowsError(try BackupService.importData(invalid, context: context))
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).count, 1)
    }

    func testConfigurationExportPreviewAndAtomicReplace() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        _ = TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-2001", context: context)
        try context.save()

        let settings = BackupSettings(
            businessName: "Studio Fit",
            operatorName: "Giulia",
            leadDays: 10,
            lowCreditThreshold: 3,
            blockDuplicateCheckIn: false,
            selectedLocationID: location.id
        )
        let data = try BackupService.exportData(context: context, settings: settings)
        let root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        XCTAssertEqual(root["version"] as? Int, 3)
        let included = try XCTUnwrap(root["includedSections"] as? [String])
        XCTAssertEqual(Set(included), Set(BackupSection.allCases.map { $0.rawValue }))
        let rawSettings = try XCTUnwrap(root["settings"] as? [String: Any])
        XCTAssertEqual(rawSettings["businessName"] as? String, "Studio Fit")
        XCTAssertEqual((rawSettings["selectedLocationID"] as? String)?.uppercased(), location.id.uuidString)

        let preview = try BackupService.preview(data: data)
        XCTAssertEqual(preview.version, 3)
        XCTAssertEqual(preview.locations, 1)
        XCTAssertEqual(preview.members, 1)
        XCTAssertTrue(preview.hasSettings)
        XCTAssertEqual(preview.totalRecords, 2)
        XCTAssertFalse(preview.isPartial)
        XCTAssertTrue(preview.summaryText.contains("Importandola verranno sostituiti"))

        // Dati aggiunti dopo l'export: la preview non deve toccarli, l'import deve sostituirli.
        _ = TestSupport.makeLocation(name: "Sede Vecchia", context: context)
        _ = TestSupport.makeMember(first: "Vecchio", last: "Iscritto", cardCode: "OLD", context: context)
        try context.save()
        _ = try BackupService.preview(data: data)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).count, 2)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 2)

        let result = try BackupService.importData(data, context: context)
        XCTAssertEqual(result.locationIDs, Set([location.id]))
        XCTAssertEqual(result.settings?.businessName, "Studio Fit")
        XCTAssertEqual(result.settings?.operatorName, "Giulia")
        XCTAssertEqual(result.settings?.leadDays, 10)
        XCTAssertEqual(result.settings?.lowCreditThreshold, 3)
        XCTAssertEqual(result.settings?.blockDuplicateCheckIn, false)
        XCTAssertEqual(result.settings?.selectedLocationID, location.id)

        let locations = try context.fetch(FetchDescriptor<Location>())
        let members = try context.fetch(FetchDescriptor<Member>())
        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.name, "Sede Centro")
        XCTAssertEqual(members.count, 1)
        XCTAssertEqual(members.first?.cardCode, "T-2001")
    }

    func testVersion1ConfigurationRemainsImportableWithoutSettings() throws {
        let location = TestSupport.makeLocation(name: "Sede v1", context: context)
        try context.save()
        let data = try BackupService.exportData(
            context: context,
            settings: BackupSettings(
                businessName: "Non trasferire",
                operatorName: "Titolare",
                leadDays: 7,
                lowCreditThreshold: 2,
                blockDuplicateCheckIn: true,
                selectedLocationID: location.id
            )
        )
        var root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        root["version"] = 1
        root.removeValue(forKey: "settings")
        root.removeValue(forKey: "includedSections")
        let legacy = try JSONSerialization.data(withJSONObject: root)

        let result = try BackupService.importData(legacy, context: context)
        XCTAssertNil(result.settings)
        XCTAssertEqual(result.locationIDs, Set([location.id]))
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).single?.name, "Sede v1")
    }

    func testFutureVersionRejectedWithoutTouchingData() throws {
        _ = TestSupport.makeLocation(name: "Sede Esistente", context: context)
        try context.save()
        let data = try BackupService.exportData(context: context)
        var root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        root["version"] = 99
        let future = try JSONSerialization.data(withJSONObject: root)

        XCTAssertThrowsError(try BackupService.importData(future, context: context))
        let locations = try context.fetch(FetchDescriptor<Location>())
        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.name, "Sede Esistente")
    }

    func testVersion2FileRemainsImportableAsFullConfiguration() throws {
        let location = TestSupport.makeLocation(name: "Sede v2", context: context)
        try context.save()
        let data = try BackupService.exportData(context: context)
        var root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        root["version"] = 2
        root.removeValue(forKey: "includedSections")
        root.removeValue(forKey: "settings")
        let legacy = try JSONSerialization.data(withJSONObject: root)

        let result = try BackupService.importData(legacy, context: context)
        XCTAssertEqual(result.sections, BackupSection.all)
        XCTAssertEqual(result.locationIDs, Set([location.id]))
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).single?.name, "Sede v2")
    }

    func testVersion3WithoutIncludedSectionsIsRejectedWithoutTouchingData() throws {
        let location = TestSupport.makeLocation(name: "Sede Esistente", context: context)
        try context.save()
        let data = try BackupService.exportData(context: context)
        var root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        root.removeValue(forKey: "includedSections")
        let incomplete = try JSONSerialization.data(withJSONObject: root)

        XCTAssertThrowsError(try BackupService.importData(incomplete, context: context)) { error in
            XCTAssertTrue(error.localizedDescription.contains("sezioni incluse"))
        }
        let locations = try context.fetch(FetchDescriptor<Location>())
        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.id, location.id)
    }

    func testSelectiveExportAndImportLeavesOtherSectionsUntouched() throws {
        let location = TestSupport.makeLocation(name: "Sede PC", context: context)
        let exportedMember = TestSupport.makeMember(first: "Anna", last: "PC", cardCode: "PC-1", context: context)
        let localMember = TestSupport.makeMember(first: "Luca", last: "Telefono", cardCode: "TEL-1", context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 10, validityDays: 180)
        context.insert(plan)
        try context.save()
        let settings = BackupSettings(
            businessName: "Solo PC",
            operatorName: "Giulia",
            leadDays: 12,
            lowCreditThreshold: 4,
            blockDuplicateCheckIn: false,
            selectedLocationID: location.id
        )
        let data = try BackupService.exportData(
            context: context,
            settings: settings,
            sections: [.settings, .members]
        )
        let root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        XCTAssertNotNil(root["members"])
        XCTAssertNotNil(root["settings"])
        XCTAssertNil(root["locations"])
        XCTAssertNil(root["memberships"])
        XCTAssertEqual(
            Set(try XCTUnwrap(root["includedSections"] as? [String])),
            Set(["settings", "members"])
        )

        let preview = try BackupService.preview(data: data)
        XCTAssertTrue(preview.isPartial)
        XCTAssertEqual(preview.sections, Set([BackupSection.settings, BackupSection.members]))
        XCTAssertEqual(preview.members, 2)
        XCTAssertTrue(preview.summaryText.contains("sostituite solo le sezioni incluse"))

        // Sul telefono esiste un abbonamento collegato a un iscritto incluso nel file:
        // solo Iscritti e Impostazioni vengono sostituiti, abbonamenti e sedi restano intatti.
        let membership = try SubscriptionService.sell(
            member: exportedMember,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 60,
            method: .cash,
            operatorName: "Test",
            context: context
        )
        try context.save()
        let membershipID = membership.id

        let result = try BackupService.importData(data, context: context)
        XCTAssertEqual(result.sections, Set([BackupSection.settings, BackupSection.members]))
        let members = try context.fetch(FetchDescriptor<Member>())
        XCTAssertEqual(Set(members.map { $0.id }), Set([exportedMember.id, localMember.id]))
        let memberships = try context.fetch(FetchDescriptor<Membership>())
        XCTAssertEqual(memberships.count, 1)
        XCTAssertEqual(memberships.first?.id, membershipID)
        XCTAssertEqual(memberships.first?.member?.id, exportedMember.id)
        XCTAssertEqual(memberships.first?.plan?.id, plan.id)
        XCTAssertEqual(result.settings?.businessName, "Solo PC")
        XCTAssertEqual(result.settings?.selectedLocationID, location.id)
        let locations = try context.fetch(FetchDescriptor<Location>())
        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.name, "Sede PC")
    }

    func testPartialImportRejectsMissingReferencedSectionsWithoutChangingData() throws {
        let location = TestSupport.makeLocation(name: "Sede Locale", context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 10, validityDays: 180)
        context.insert(plan)
        let member = TestSupport.makeMember(first: "Anna", last: "Bianchi", context: context)
        _ = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 80,
            method: .card,
            operatorName: "Test",
            context: context
        )
        try context.save()
        let data = try BackupService.exportData(context: context, sections: [.memberships])

        // Sul dispositivo non esistono né l'iscritto, né il piano, né la sede referenziati.
        try BackupService.clearAll(context: context)
        let otherLocation = TestSupport.makeLocation(name: "Altra Sede", context: context)
        try context.save()

        XCTAssertThrowsError(try BackupService.importData(data, context: context)) { error in
            XCTAssertTrue(error.localizedDescription.contains("riferimenti mancanti"))
        }
        XCTAssertEqual(try context.fetch(FetchDescriptor<Membership>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<Member>()).count, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<MembershipPlan>()).count, 0)
        let locations = try context.fetch(FetchDescriptor<Location>())
        XCTAssertEqual(locations.count, 1)
        XCTAssertEqual(locations.first?.id, otherLocation.id)
    }

    func testImportedSettingsAreValidatedAgainstLocations() throws {
        let location = TestSupport.makeLocation(name: "Sede Centro", context: context)
        try context.save()
        let data = try BackupService.exportData(
            context: context,
            settings: BackupSettings(
                businessName: "Studio",
                operatorName: "Titolare",
                leadDays: 7,
                lowCreditThreshold: 2,
                blockDuplicateCheckIn: true,
                selectedLocationID: location.id
            )
        )
        var root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        var rawSettings = try XCTUnwrap(root["settings"] as? [String: Any])
        rawSettings["selectedLocationID"] = UUID().uuidString
        rawSettings["leadDays"] = 99
        rawSettings["lowCreditThreshold"] = -4
        rawSettings["operatorName"] = "  "
        root["settings"] = rawSettings
        let modified = try JSONSerialization.data(withJSONObject: root)

        let result = try BackupService.importData(modified, context: context)
        XCTAssertNil(result.settings?.selectedLocationID)
        XCTAssertEqual(result.settings?.leadDays, 30)
        XCTAssertEqual(result.settings?.lowCreditThreshold, 0)
        XCTAssertEqual(result.settings?.operatorName, "Titolare")
        XCTAssertEqual(try context.fetch(FetchDescriptor<Location>()).count, 1)
    }
}

private extension Array {
    var single: Element? { count == 1 ? first : nil }
}

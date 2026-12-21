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
}

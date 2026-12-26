import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class CheckInServiceTests: XCTestCase {
    private var context: ModelContext!

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    func testCheckInDecrementsCredits() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 5)
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 50,
            method: .cash,
            operatorName: "Test",
            context: context
        )

        let checkIn = try CheckInService.checkIn(
            member: member,
            location: location,
            membership: membership,
            blockDuplicates: true,
            operatorName: "Test",
            context: context
        )

        XCTAssertEqual(checkIn.kind, .membership)
        XCTAssertEqual(membership.creditsRemaining, 4)
        XCTAssertEqual(checkIn.locationID, location.id)
        XCTAssertEqual(try context.fetch(FetchDescriptor<CheckIn>()).count, 1)
    }

    func testTimeBasedCheckInDoesNotUseCredits() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan()
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 60,
            method: .card,
            operatorName: "Test",
            context: context
        )

        _ = try CheckInService.checkIn(
            member: member,
            location: location,
            membership: membership,
            blockDuplicates: false,
            operatorName: "Test",
            context: context
        )
        _ = try CheckInService.checkIn(
            member: member,
            location: location,
            membership: membership,
            blockDuplicates: false,
            operatorName: "Test",
            context: context
        )

        XCTAssertEqual(membership.creditsRemaining, 0)
        XCTAssertEqual(try context.fetch(FetchDescriptor<CheckIn>()).count, 2)
    }

    func testDuplicateCheckInIsBlocked() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 5)
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 50,
            method: .cash,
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

        XCTAssertThrowsError(
            try CheckInService.checkIn(
                member: member,
                location: location,
                membership: membership,
                blockDuplicates: true,
                operatorName: "Test",
                context: context
            )
        ) { error in
            XCTAssertEqual(error as? AppError, AppError.alreadyCheckedIn)
        }
        XCTAssertEqual(membership.creditsRemaining, 4)
    }

    func testCheckInWithoutMembershipThrows() {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)

        XCTAssertThrowsError(
            try CheckInService.checkIn(
                member: member,
                location: location,
                membership: nil,
                blockDuplicates: true,
                operatorName: "Test",
                context: context
            )
        ) { error in
            XCTAssertEqual(error as? AppError, AppError.noActiveMembership)
        }
    }

    func testExhaustedCreditsThrow() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 1)
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 20,
            method: .cash,
            operatorName: "Test",
            context: context
        )

        _ = try CheckInService.checkIn(
            member: member,
            location: location,
            membership: membership,
            blockDuplicates: false,
            operatorName: "Test",
            context: context
        )

        XCTAssertThrowsError(
            try CheckInService.checkIn(
                member: member,
                location: location,
                membership: membership,
                blockDuplicates: false,
                operatorName: "Test",
                context: context
            )
        ) { error in
            XCTAssertEqual(error as? AppError, AppError.noCredits)
        }
        XCTAssertEqual(membership.creditsRemaining, 0)
    }

    func testWrongLocationIsRejected() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 5)
        plan.allowedLocationIDs = [locationA.id]
        context.insert(plan)
        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: locationA,
            startDate: .now.startOfDay,
            price: 50,
            method: .cash,
            operatorName: "Test",
            context: context
        )

        XCTAssertThrowsError(
            try CheckInService.checkIn(
                member: member,
                location: locationB,
                membership: membership,
                blockDuplicates: true,
                operatorName: "Test",
                context: context
            )
        ) { error in
            XCTAssertEqual(error as? AppError, AppError.wrongLocation)
        }
        XCTAssertEqual(membership.creditsRemaining, 5)
    }

    func testSellSingleEntryForGuest() throws {
        let location = TestSupport.makeLocation(price: 12, context: context)

        let checkIn = try CheckInService.sellSingleEntry(
            member: nil,
            guestName: "Ospite Prova",
            location: location,
            amount: 12,
            method: .cash,
            operatorName: "Test",
            context: context
        )

        let payments = try context.fetch(FetchDescriptor<Payment>())
        XCTAssertEqual(checkIn.kind, .singleEntry)
        XCTAssertEqual(checkIn.displayName, "Ospite Prova")
        XCTAssertEqual(checkIn.amountPaid, 12)
        XCTAssertEqual(payments.count, 1)
        XCTAssertEqual(payments.first?.amount, 12)
        XCTAssertEqual(payments.first?.kind, "singleEntry")
        XCTAssertTrue(payments.first?.receiptNumber.hasPrefix("RIC-") ?? false)
    }

    func testCheckInsTodayFiltersByLocation() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let earlier = CheckIn(date: .now, locationID: locationA.id)
        let other = CheckIn(date: .now, locationID: locationB.id)
        let yesterday = CheckIn(date: Calendar.current.date(byAdding: .day, value: -1, to: .now) ?? .now, locationID: locationA.id)
        context.insert(earlier)
        context.insert(other)
        context.insert(yesterday)
        try context.save()

        let all = try context.fetch(FetchDescriptor<CheckIn>())
        let todayA = CheckInService.checkInsToday(all, locationID: locationA.id)
        XCTAssertEqual(todayA.count, 1)
        XCTAssertEqual(todayA.first?.locationID, locationA.id)
        XCTAssertEqual(CheckInService.checkInsToday(all, locationID: nil).count, 2)
    }
}

import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class SubscriptionServiceTests: XCTestCase {
    private var context: ModelContext!
    private var calendar: Calendar { Calendar.current }

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    func testSellCreatesMembershipAndPayment() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 10, validityDays: 90)
        context.insert(plan)
        let start = Date.now.startOfDay

        let membership = try SubscriptionService.sell(
            member: member,
            plan: plan,
            location: location,
            startDate: start,
            price: 80,
            method: .card,
            operatorName: "Test",
            context: context
        )

        XCTAssertEqual(membership.creditsRemaining, 10)
        XCTAssertEqual(membership.pricePaid, 80)
        XCTAssertEqual(membership.graceDays, plan.graceDays)
        XCTAssertEqual(membership.endDate, calendar.date(byAdding: .day, value: 90, to: start))
        XCTAssertEqual(membership.member?.id, member.id)
        XCTAssertEqual(member.memberships.count, 1)

        let payments = try context.fetch(FetchDescriptor<Payment>())
        XCTAssertEqual(payments.count, 1)
        XCTAssertEqual(payments.first?.amount, 80)
        XCTAssertEqual(payments.first?.method, .card)
        XCTAssertEqual(payments.first?.kind, "membership")
        XCTAssertEqual(payments.first?.membership?.id, membership.id)
        XCTAssertEqual(payments.first?.locationID, location.id)
    }

    func testTimePlanHasDurationExpiry() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan(durationDays: 30)
        context.insert(plan)
        let start = calendar.startOfDay(for: .now)

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: location.id,
            startDate: start,
            price: 60,
            context: context
        )

        XCTAssertEqual(membership.creditsRemaining, 0)
        XCTAssertEqual(membership.endDate, calendar.date(byAdding: .day, value: 30, to: start))
        XCTAssertEqual(membership.status, .active)
        XCTAssertTrue(membership.isUsable)
    }

    func testCreditsPlanWithoutValidityNeverExpires() throws {
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 5, validityDays: 0)
        context.insert(plan)

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: nil,
            startDate: .now.startOfDay,
            price: 45,
            context: context
        )

        XCTAssertNil(membership.endDate)
        XCTAssertEqual(membership.expiryDescription, "Nessuna scadenza")
        XCTAssertEqual(membership.status, .active)
    }

    func testExpiredMembershipStatus() throws {
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan(durationDays: 30)
        context.insert(plan)
        let longAgo = calendar.date(byAdding: .day, value: -60, to: calendar.startOfDay(for: .now)) ?? .now

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: nil,
            startDate: longAgo,
            price: 60,
            context: context
        )

        XCTAssertEqual(membership.status, .expired)
        XCTAssertFalse(membership.isUsable)
    }

    func testGraceDaysKeepMembershipUsable() throws {
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan(durationDays: 30)
        plan.graceDays = 5
        context.insert(plan)
        let start = calendar.date(byAdding: .day, value: -33, to: calendar.startOfDay(for: .now)) ?? .now

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: nil,
            startDate: start,
            price: 60,
            context: context
        )

        XCTAssertEqual(membership.graceDays, 5)
        XCTAssertNotEqual(membership.status, .expired)
        XCTAssertTrue(membership.isUsable)
    }

    func testExpiringMembershipDetectedWithinLeadDays() throws {
        let location = TestSupport.makeLocation(context: context)
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan(durationDays: 30)
        context.insert(plan)
        let start = calendar.date(byAdding: .day, value: -27, to: calendar.startOfDay(for: .now)) ?? .now

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: location.id,
            startDate: start,
            price: 60,
            context: context
        )
        _ = try SubscriptionService.sell(
            member: TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-0002", context: context),
            plan: plan,
            location: location,
            startDate: .now.startOfDay,
            price: 60,
            method: .cash,
            operatorName: "Test",
            context: context
        )

        let all = try context.fetch(FetchDescriptor<Membership>())
        let expiring = SubscriptionService.expiring(memberships: all, withinDays: 7, locationID: location.id)
        XCTAssertEqual(expiring.count, 1)
        XCTAssertEqual(expiring.first?.id, membership.id)
        XCTAssertEqual(membership.status, .expiring)
        XCTAssertEqual(membership.daysRemaining, 3)
    }

    func testFreezeAndUnfreezeExtendEndDate() throws {
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeTimePlan(durationDays: 30)
        plan.maxFreezes = 1
        context.insert(plan)
        let start = calendar.startOfDay(for: .now)

        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: nil,
            startDate: start,
            price: 60,
            context: context
        )
        let originalEnd = membership.endDate

        SubscriptionService.freeze(membership, context: context)
        XCTAssertTrue(membership.isSuspended)
        XCTAssertEqual(membership.status, .suspended)
        XCTAssertEqual(membership.freezeCount, 1)
        XCTAssertFalse(membership.canFreeze())
        XCTAssertFalse(membership.isUsable)

        // Simula una sospensione iniziata 10 giorni fa.
        membership.suspendedAt = calendar.date(byAdding: .day, value: -10, to: calendar.startOfDay(for: .now))
        try context.save()

        SubscriptionService.unfreeze(membership, context: context)
        XCTAssertFalse(membership.isSuspended)
        XCTAssertNil(membership.suspendedAt)
        let expectedEnd = originalEnd.flatMap { calendar.date(byAdding: .day, value: 10, to: $0) }
        XCTAssertEqual(membership.endDate, expectedEnd)
    }

    func testCancelMakesMembershipUnusable() throws {
        let member = TestSupport.makeMember(context: context)
        let plan = TestSupport.makeCreditsPlan(credits: 5)
        context.insert(plan)
        let membership = try SubscriptionService.create(
            member: member,
            plan: plan,
            locationID: nil,
            startDate: .now.startOfDay,
            price: 50,
            context: context
        )

        SubscriptionService.cancel(membership, context: context)
        XCTAssertEqual(membership.status, .cancelled)
        XCTAssertFalse(membership.isUsable)
        XCTAssertNil(member.activeMembership)
    }

    func testBestMembershipPrefersEarliestExpiryAndLocation() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let member = TestSupport.makeMember(context: context)
        let monthly = TestSupport.makeTimePlan(durationDays: 30)
        let quarterly = TestSupport.makeTimePlan(durationDays: 90)
        context.insert(monthly)
        context.insert(quarterly)

        _ = try SubscriptionService.create(
            member: member,
            plan: quarterly,
            locationID: locationA.id,
            startDate: .now.startOfDay,
            price: 160,
            context: context
        )
        let shorter = try SubscriptionService.create(
            member: member,
            plan: monthly,
            locationID: locationB.id,
            startDate: .now.startOfDay,
            price: 60,
            context: context
        )

        XCTAssertEqual(SubscriptionService.bestMembership(for: member, locationID: locationB.id)?.id, shorter.id)
        XCTAssertEqual(SubscriptionService.bestMembership(for: member, locationID: nil)?.id, shorter.id)
        XCTAssertNotNil(SubscriptionService.bestMembership(for: member, locationID: locationA.id))
    }
}

import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class ReportingServiceTests: XCTestCase {
    private var context: ModelContext!
    private var calendar: Calendar { Calendar.current }

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    private func date(daysAgo: Int, hour: Int = 12) -> Date {
        let day = calendar.date(byAdding: .day, value: -daysAgo, to: calendar.startOfDay(for: .now)) ?? .now
        return calendar.date(bySettingHour: hour, minute: 0, second: 0, of: day) ?? day
    }

    private func makePayment(amount: Double, method: PaymentMethod, daysAgo: Int, location: Location? = nil, receipt: String = "RIC-1") -> Payment {
        let payment = Payment(
            date: date(daysAgo: daysAgo),
            amount: amount,
            method: method,
            locationID: location?.id,
            receiptNumber: receipt,
            kind: "membership"
        )
        context.insert(payment)
        return payment
    }

    func testFilteredTotalAndAverageTicket() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let from = date(daysAgo: 6, hour: 0)
        let to = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: .now)) ?? .now

        makePayment(amount: 50, method: .cash, daysAgo: 5, location: locationA)
        makePayment(amount: 30, method: .card, daysAgo: 2, location: locationB)
        makePayment(amount: 100, method: .cash, daysAgo: 10, location: locationA)

        let payments = try context.fetch(FetchDescriptor<Payment>())
        let all = ReportingService.filtered(payments, from: from, to: to, locationID: nil)
        XCTAssertEqual(all.count, 2)
        XCTAssertEqual(ReportingService.total(payments, from: from, to: to, locationID: nil), 80, accuracy: 0.001)
        XCTAssertEqual(ReportingService.total(payments, from: from, to: to, locationID: locationA.id), 50, accuracy: 0.001)
        XCTAssertEqual(ReportingService.averageTicket(payments: payments, from: from, to: to, locationID: nil), 40, accuracy: 0.001)
        XCTAssertEqual(ReportingService.averageTicket(payments: payments, from: from, to: to, locationID: UUID()), 0, accuracy: 0.001)
    }

    func testMethodAndLocationTotals() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let from = date(daysAgo: 6, hour: 0)
        let to = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: .now)) ?? .now

        makePayment(amount: 50, method: .cash, daysAgo: 5, location: locationA, receipt: "RIC-1")
        makePayment(amount: 30, method: .card, daysAgo: 2, location: locationB, receipt: "RIC-2")
        makePayment(amount: 20, method: .cash, daysAgo: 1, location: locationA, receipt: "RIC-3")

        let payments = try context.fetch(FetchDescriptor<Payment>())
        let methods = ReportingService.methodTotals(payments: payments, from: from, to: to, locationID: nil)
        XCTAssertEqual(methods.count, 2)
        XCTAssertEqual(methods.first?.method, .cash)
        XCTAssertEqual(methods.first?.amount ?? 0, 70, accuracy: 0.001)
        XCTAssertEqual(methods.first?.count, 2)
        XCTAssertEqual(methods.last?.method, .card)

        let locations = ReportingService.locationTotals(payments: payments, locations: [locationA, locationB], from: from, to: to)
        XCTAssertEqual(locations.count, 2)
        XCTAssertEqual(locations.first?.id, locationA.id)
        XCTAssertEqual(locations.first?.amount ?? 0, 70, accuracy: 0.001)
        XCTAssertEqual(locations.first?.count, 2)
        XCTAssertEqual(locations.last?.count, 1)
    }

    func testDailyRevenueCoversSevenDays() throws {
        let location = TestSupport.makeLocation(context: context)
        makePayment(amount: 40, method: .cash, daysAgo: 0, location: location)
        makePayment(amount: 60, method: .card, daysAgo: 0, location: location)
        makePayment(amount: 25, method: .cash, daysAgo: 3, location: location)
        makePayment(amount: 999, method: .cash, daysAgo: 20, location: location)

        let payments = try context.fetch(FetchDescriptor<Payment>())
        let data = ReportingService.dailyRevenue(payments: payments, days: 7, locationID: location.id)

        XCTAssertEqual(data.count, 7)
        XCTAssertEqual(data.last?.amount ?? 0, 100, accuracy: 0.001)
        XCTAssertEqual(data[3].amount, 25, accuracy: 0.001)
        XCTAssertEqual(data.reduce(0) { $0 + $1.amount }, 125, accuracy: 0.001)
        XCTAssertTrue(calendar.isDateInToday(data.last?.date ?? .distantPast))
    }

    func testEntryCountFiltersByDateAndLocation() throws {
        let locationA = TestSupport.makeLocation(name: "A", context: context)
        let locationB = TestSupport.makeLocation(name: "B", context: context)
        let from = date(daysAgo: 6, hour: 0)
        let to = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: .now)) ?? .now

        let entries = [
            CheckIn(date: date(daysAgo: 1), locationID: locationA.id),
            CheckIn(date: date(daysAgo: 2), locationID: locationA.id),
            CheckIn(date: date(daysAgo: 1), locationID: locationB.id),
            CheckIn(date: date(daysAgo: 15), locationID: locationA.id)
        ]
        entries.forEach { context.insert($0) }
        try context.save()

        let all = try context.fetch(FetchDescriptor<CheckIn>())
        XCTAssertEqual(ReportingService.entryCount(checkIns: all, from: from, to: to, locationID: nil), 3)
        XCTAssertEqual(ReportingService.entryCount(checkIns: all, from: from, to: to, locationID: locationA.id), 2)
        XCTAssertEqual(ReportingService.entryCount(checkIns: all, from: from, to: to, locationID: locationB.id), 1)
    }

    func testOccupancyComputesRateFromConfirmedBookings() throws {
        let location = TestSupport.makeLocation(context: context)
        let room = Room(name: "Sala", capacity: 4, location: location)
        context.insert(room)
        let course = Course(name: "Yoga", location: location, room: room, capacity: 4, durationMinutes: 60, weekday: 2, startHour: 10)
        context.insert(course)
        let start = date(daysAgo: 1, hour: 10)
        let session = CourseSession(
            startDate: start,
            endDate: calendar.date(byAdding: .minute, value: 60, to: start) ?? start,
            course: course,
            room: room
        )
        context.insert(session)

        let first = TestSupport.makeMember(first: "A", last: "Uno", cardCode: "T-1", context: context)
        let second = TestSupport.makeMember(first: "B", last: "Due", cardCode: "T-2", context: context)
        let third = TestSupport.makeMember(first: "C", last: "Tre", cardCode: "T-3", context: context)
        context.insert(Booking(status: .confirmed, session: session, member: first))
        context.insert(Booking(status: .attended, session: session, member: second))
        context.insert(Booking(status: .cancelled, session: session, member: third))
        try context.save()

        let cancelled = CourseSession(
            startDate: start,
            endDate: calendar.date(byAdding: .minute, value: 60, to: start) ?? start,
            course: course,
            room: room,
            isCancelled: true
        )
        context.insert(cancelled)
        try context.save()

        let sessions = try context.fetch(FetchDescriptor<CourseSession>())
        let from = date(daysAgo: 6, hour: 0)
        let to = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: .now)) ?? .now
        let rows = ReportingService.occupancy(sessions: sessions, from: from, to: to)

        XCTAssertEqual(rows.count, 1)
        XCTAssertEqual(rows.first?.booked, 2)
        XCTAssertEqual(rows.first?.capacity, 4)
        XCTAssertEqual(rows.first?.rate ?? 0, 0.5, accuracy: 0.001)
    }
}

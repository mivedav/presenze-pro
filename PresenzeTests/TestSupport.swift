import Foundation
import SwiftData
import XCTest
@testable import Presenze

enum TestSupport {
    static func makeContainer() throws -> ModelContainer {
        let schema = Schema([
            Location.self,
            Room.self,
            Member.self,
            MembershipPlan.self,
            Membership.self,
            CheckIn.self,
            Payment.self,
            Course.self,
            CourseSession.self,
            Booking.self,
            Instructor.self,
            StaffUser.self,
            AuditLog.self
        ])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: schema, configurations: [configuration])
    }

    static func makeContext() throws -> ModelContext {
        let container = try makeContainer()
        return ModelContext(container)
    }

    static func makeLocation(
        name: String = "Sede Test",
        price: Double = 12,
        context: ModelContext
    ) -> Location {
        let location = Location(name: name, singleEntryPrice: price)
        context.insert(location)
        return location
    }

    static func makeMember(
        first: String = "Mario",
        last: String = "Rossi",
        cardCode: String = "T-0001",
        context: ModelContext
    ) -> Member {
        let member = Member(firstName: first, lastName: last, cardCode: cardCode)
        context.insert(member)
        return member
    }

    static func makeCreditsPlan(credits: Int = 5, validityDays: Int = 30) -> MembershipPlan {
        MembershipPlan(
            name: "Pacchetto \(credits)",
            type: .credits,
            price: 50,
            credits: credits,
            durationDays: 0,
            validityDays: validityDays,
            maxFreezes: 1
        )
    }

    static func makeTimePlan(durationDays: Int = 30, price: Double = 60) -> MembershipPlan {
        MembershipPlan(
            name: "Mensile",
            type: .time,
            price: price,
            credits: 0,
            durationDays: durationDays,
            validityDays: 0,
            maxFreezes: 2
        )
    }
}

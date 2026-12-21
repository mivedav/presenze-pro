import Foundation
import SwiftData

@Model
final class MembershipPlan {
    var id: UUID
    var name: String
    var type: PlanType
    var price: Double
    var credits: Int
    var durationDays: Int
    var validityDays: Int
    var graceDays: Int
    var maxFreezes: Int
    var allowedLocationIDs: [UUID]
    var colorHex: String
    var notes: String
    var isActive: Bool
    var createdAt: Date

    init(
        id: UUID = UUID(),
        name: String,
        type: PlanType,
        price: Double,
        credits: Int = 0,
        durationDays: Int = 30,
        validityDays: Int = 0,
        graceDays: Int = 0,
        maxFreezes: Int = 1,
        allowedLocationIDs: [UUID] = [],
        colorHex: String = "#0E7C6B",
        notes: String = "",
        isActive: Bool = true,
        createdAt: Date = .now
    ) {
        self.id = id
        self.name = name
        self.type = type
        self.price = price
        self.credits = credits
        self.durationDays = durationDays
        self.validityDays = validityDays
        self.graceDays = graceDays
        self.maxFreezes = maxFreezes
        self.allowedLocationIDs = allowedLocationIDs
        self.colorHex = colorHex
        self.notes = notes
        self.isActive = isActive
        self.createdAt = createdAt
    }

    var typeDescription: String {
        switch type {
        case .credits:
            let validity = validityDays > 0 ? "valido \(validityDays) giorni" : "senza scadenza"
            return "\(credits) ingressi · \(validity)"
        case .time:
            return "\(durationDays) giorni · ingressi illimitati"
        }
    }

    func isValid(for locationID: UUID) -> Bool {
        allowedLocationIDs.isEmpty || allowedLocationIDs.contains(locationID)
    }
}

@Model
final class Membership {
    var id: UUID
    var member: Member?
    var plan: MembershipPlan?
    var startDate: Date
    var endDate: Date?
    var creditsRemaining: Int
    var pricePaid: Double
    var purchasedAtLocationID: UUID?
    var isSuspended: Bool
    var suspendedAt: Date?
    var freezeCount: Int
    var isCancelled: Bool
    var graceDays: Int
    var notes: String
    var createdAt: Date

    init(
        id: UUID = UUID(),
        member: Member? = nil,
        plan: MembershipPlan? = nil,
        startDate: Date = .now,
        endDate: Date? = nil,
        creditsRemaining: Int = 0,
        pricePaid: Double = 0,
        purchasedAtLocationID: UUID? = nil,
        isSuspended: Bool = false,
        suspendedAt: Date? = nil,
        freezeCount: Int = 0,
        isCancelled: Bool = false,
        graceDays: Int = 0,
        notes: String = "",
        createdAt: Date = .now
    ) {
        self.id = id
        self.member = member
        self.plan = plan
        self.startDate = startDate
        self.endDate = endDate
        self.creditsRemaining = creditsRemaining
        self.pricePaid = pricePaid
        self.purchasedAtLocationID = purchasedAtLocationID
        self.isSuspended = isSuspended
        self.suspendedAt = suspendedAt
        self.freezeCount = freezeCount
        self.isCancelled = isCancelled
        self.graceDays = graceDays
        self.notes = notes
        self.createdAt = createdAt
    }

    var planName: String {
        plan?.name ?? "Abbonamento"
    }

    var status: MembershipStatus {
        if isCancelled { return .cancelled }
        if isSuspended { return .suspended }
        if let endDate {
            let calendar = Calendar.current
            let graceEnd = calendar.date(byAdding: .day, value: graceDays, to: endDate) ?? endDate
            if graceEnd < .now { return .expired }
        }
        if plan?.type == .credits && creditsRemaining <= 0 {
            return .exhausted
        }
        if let remaining = daysRemaining, remaining <= 7 {
            return .expiring
        }
        return .active
    }

    var isUsable: Bool {
        status == .active || status == .expiring
    }

    var daysRemaining: Int? {
        guard let endDate else { return nil }
        let calendar = Calendar.current
        return calendar.dateComponents(
            [.day],
            from: calendar.startOfDay(for: .now),
            to: calendar.startOfDay(for: endDate)
        ).day
    }

    var expiryDescription: String {
        guard let endDate else { return "Nessuna scadenza" }
        if let remaining = daysRemaining {
            if remaining < 0 { return "Scaduto il \(endDate.shortDate)" }
            if remaining == 0 { return "Scade oggi" }
            if remaining == 1 { return "Scade domani" }
            return "Scade tra \(remaining) giorni"
        }
        return endDate.shortDate
    }

    var creditsDescription: String {
        guard let plan else { return "—" }
        if plan.type == .time { return "Ingressi illimitati" }
        return "\(creditsRemaining) ingressi residui"
    }

    var isTimeBased: Bool {
        plan?.type == .time
    }

    func isValid(for locationID: UUID) -> Bool {
        guard let plan else { return true }
        return plan.isValid(for: locationID)
    }

    func canFreeze() -> Bool {
        !isSuspended && !isCancelled && freezeCount < (plan?.maxFreezes ?? 0)
    }
}

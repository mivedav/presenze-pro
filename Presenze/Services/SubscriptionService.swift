import Foundation
import SwiftData

struct SubscriptionService {
    @discardableResult
    static func create(
        member: Member,
        plan: MembershipPlan,
        locationID: UUID?,
        startDate: Date,
        price: Double,
        context: ModelContext
    ) throws -> Membership {
        let endDate: Date? = {
            switch plan.type {
            case .time:
                return Calendar.current.date(byAdding: .day, value: max(plan.durationDays, 1), to: startDate)
            case .credits:
                guard plan.validityDays > 0 else { return nil }
                return Calendar.current.date(byAdding: .day, value: plan.validityDays, to: startDate)
            }
        }()

        let membership = Membership(
            member: member,
            plan: plan,
            startDate: startDate,
            endDate: endDate,
            creditsRemaining: plan.type == .credits ? plan.credits : 0,
            pricePaid: price,
            purchasedAtLocationID: locationID,
            graceDays: plan.graceDays
        )
        context.insert(membership)
        try context.save()
        AuditService.log(
            "Nuovo abbonamento",
            details: "\(member.fullName) · \(plan.name) · \(price.euro)",
            actor: "Sistema",
            context: context
        )
        return membership
    }

    @discardableResult
    static func sell(
        member: Member,
        plan: MembershipPlan,
        location: Location,
        startDate: Date,
        price: Double,
        method: PaymentMethod,
        operatorName: String,
        context: ModelContext
    ) throws -> Membership {
        let membership = try create(
            member: member,
            plan: plan,
            locationID: location.id,
            startDate: startDate,
            price: price,
            context: context
        )

        let payment = Payment(
            amount: price,
            method: method,
            member: member,
            membership: membership,
            locationID: location.id,
            receiptNumber: ReceiptService.nextReceiptNumber(context: context),
            kind: "membership",
            note: plan.name
        )
        context.insert(payment)
        try context.save()
        return membership
    }

    static func freeze(_ membership: Membership, context: ModelContext) {
        guard membership.canFreeze() else { return }
        membership.isSuspended = true
        membership.suspendedAt = .now
        membership.freezeCount += 1
        try? context.save()
        AuditService.log(
            "Sospensione abbonamento",
            details: membership.member?.fullName ?? "—",
            actor: "Sistema",
            context: context
        )
    }

    static func unfreeze(_ membership: Membership, context: ModelContext) {
        guard membership.isSuspended else { return }
        if let suspendedAt = membership.suspendedAt,
           let endDate = membership.endDate {
            let frozenDays = Calendar.current.dateComponents(
                [.day],
                from: suspendedAt.startOfDay,
                to: Date.now.startOfDay
            ).day ?? 0
            if frozenDays > 0 {
                membership.endDate = Calendar.current.date(byAdding: .day, value: frozenDays, to: endDate)
            }
        }
        membership.isSuspended = false
        membership.suspendedAt = nil
        try? context.save()
        AuditService.log(
            "Riattivazione abbonamento",
            details: membership.member?.fullName ?? "—",
            actor: "Sistema",
            context: context
        )
    }

    static func cancel(_ membership: Membership, context: ModelContext) {
        membership.isCancelled = true
        membership.isSuspended = false
        try? context.save()
        AuditService.log(
            "Annullamento abbonamento",
            details: membership.member?.fullName ?? "—",
            actor: "Sistema",
            context: context
        )
    }

    static func bestMembership(for member: Member, locationID: UUID?) -> Membership? {
        member.memberships
            .filter { membership in
                guard membership.isUsable else { return false }
                guard let locationID else { return true }
                return membership.isValid(for: locationID)
            }
            .sorted { ($0.endDate ?? .distantFuture) < ($1.endDate ?? .distantFuture) }
            .first
    }

    static func expiring(
        memberships: [Membership],
        withinDays days: Int,
        locationID: UUID? = nil
    ) -> [Membership] {
        memberships
            .filter { membership in
                guard membership.isUsable else { return false }
                guard let remaining = membership.daysRemaining else { return false }
                guard remaining >= 0 && remaining <= days else { return false }
                if let locationID {
                    return membership.isValid(for: locationID)
                }
                return true
            }
            .sorted { ($0.daysRemaining ?? 0) < ($1.daysRemaining ?? 0) }
    }
}

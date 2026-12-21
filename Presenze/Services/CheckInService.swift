import Foundation
import SwiftData

struct CheckInService {
    @discardableResult
    static func checkIn(
        member: Member,
        location: Location,
        membership: Membership?,
        blockDuplicates: Bool,
        operatorName: String,
        context: ModelContext
    ) throws -> CheckIn {
        guard member.isActive else { throw AppError.memberInactive }

        guard let membership = membership ?? SubscriptionService.bestMembership(for: member, locationID: location.id) else {
            throw AppError.noActiveMembership
        }
        guard membership.isValid(for: location.id) else { throw AppError.wrongLocation }
        guard membership.isUsable else {
            throw membership.status == .exhausted ? AppError.noCredits : AppError.membershipExpired
        }

        if blockDuplicates && hasCheckedInToday(member: member, locationID: location.id) {
            throw AppError.alreadyCheckedIn
        }

        if membership.plan?.type == .credits {
            guard membership.creditsRemaining > 0 else { throw AppError.noCredits }
            membership.creditsRemaining -= 1
        }

        let checkIn = CheckIn(
            kind: .membership,
            member: member,
            membership: membership,
            locationID: location.id,
            operatorName: operatorName
        )
        context.insert(checkIn)
        try context.save()
        AuditService.log(
            "Ingresso",
            details: "\(member.fullName) · \(location.name)",
            actor: operatorName,
            context: context
        )
        return checkIn
    }

    @discardableResult
    static func sellSingleEntry(
        member: Member?,
        guestName: String,
        location: Location,
        amount: Double,
        method: PaymentMethod,
        operatorName: String,
        context: ModelContext
    ) throws -> CheckIn {
        guard member != nil || !guestName.trimmed.isEmpty else { throw AppError.missingMember }

        let payment = Payment(
            amount: amount,
            method: method,
            member: member,
            locationID: location.id,
            receiptNumber: ReceiptService.nextReceiptNumber(context: context),
            kind: "singleEntry",
            note: member == nil ? guestName.trimmed : ""
        )
        context.insert(payment)

        let checkIn = CheckIn(
            kind: .singleEntry,
            member: member,
            locationID: location.id,
            amountPaid: amount,
            operatorName: operatorName,
            note: member == nil ? guestName.trimmed : ""
        )
        context.insert(checkIn)
        try context.save()
        AuditService.log(
            "Ingresso singolo",
            details: "\(member?.fullName ?? guestName) · \(location.name) · \(amount.euro)",
            actor: operatorName,
            context: context
        )
        return checkIn
    }

    static func hasCheckedInToday(member: Member, locationID: UUID?) -> Bool {
        let calendar = Calendar.current
        return member.checkIns.contains { checkIn in
            guard calendar.isDateInToday(checkIn.date) else { return false }
            if let locationID {
                return checkIn.locationID == locationID
            }
            return true
        }
    }

    static func checkInsToday(_ checkIns: [CheckIn], locationID: UUID?) -> [CheckIn] {
        let calendar = Calendar.current
        return checkIns
            .filter { checkIn in
                guard calendar.isDateInToday(checkIn.date) else { return false }
                if let locationID {
                    return checkIn.locationID == locationID
                }
                return true
            }
            .sorted { $0.date > $1.date }
    }
}

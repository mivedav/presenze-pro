import Foundation
import SwiftData

@Model
final class CheckIn {
    var id: UUID
    var date: Date
    var kind: CheckInKind
    var member: Member?
    var membership: Membership?
    var locationID: UUID?
    var amountPaid: Double
    var operatorName: String
    var note: String
    var courseSessionID: UUID?

    init(
        id: UUID = UUID(),
        date: Date = .now,
        kind: CheckInKind = .membership,
        member: Member? = nil,
        membership: Membership? = nil,
        locationID: UUID? = nil,
        amountPaid: Double = 0,
        operatorName: String = "",
        note: String = "",
        courseSessionID: UUID? = nil
    ) {
        self.id = id
        self.date = date
        self.kind = kind
        self.member = member
        self.membership = membership
        self.locationID = locationID
        self.amountPaid = amountPaid
        self.operatorName = operatorName
        self.note = note
        self.courseSessionID = courseSessionID
    }

    var displayName: String {
        if let member { return member.fullName }
        return note.isEmpty ? "Ospite" : note
    }
}

@Model
final class Payment {
    var id: UUID
    var date: Date
    var amount: Double
    var method: PaymentMethod
    var member: Member?
    var membership: Membership?
    var locationID: UUID?
    var receiptNumber: String
    var kind: String
    var note: String

    init(
        id: UUID = UUID(),
        date: Date = .now,
        amount: Double = 0,
        method: PaymentMethod = .cash,
        member: Member? = nil,
        membership: Membership? = nil,
        locationID: UUID? = nil,
        receiptNumber: String = "",
        kind: String = "membership",
        note: String = ""
    ) {
        self.id = id
        self.date = date
        self.amount = amount
        self.method = method
        self.member = member
        self.membership = membership
        self.locationID = locationID
        self.receiptNumber = receiptNumber
        self.kind = kind
        self.note = note
    }

    var kindDescription: String {
        switch kind {
        case "membership": return "Abbonamento"
        case "singleEntry": return "Ingresso singolo"
        default: return "Altro"
        }
    }
}

@Model
final class AuditLog {
    var id: UUID
    var date: Date
    var actor: String
    var action: String
    var details: String

    init(
        id: UUID = UUID(),
        date: Date = .now,
        actor: String = "",
        action: String = "",
        details: String = ""
    ) {
        self.id = id
        self.date = date
        self.actor = actor
        self.action = action
        self.details = details
    }
}

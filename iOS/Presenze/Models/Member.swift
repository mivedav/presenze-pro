import Foundation
import SwiftData

@Model
final class Member {
    var id: UUID
    var firstName: String
    var lastName: String
    var phone: String
    var email: String
    var birthDate: Date?
    var taxCode: String
    var cardCode: String
    var photoData: Data?
    var isActive: Bool
    var allowedLocationIDs: [UUID]
    var gdprConsent: Bool
    var marketingConsent: Bool
    var notes: String
    var createdAt: Date

    @Relationship(deleteRule: .cascade, inverse: \Membership.member)
    var memberships: [Membership]

    @Relationship(deleteRule: .cascade, inverse: \CheckIn.member)
    var checkIns: [CheckIn]

    @Relationship(deleteRule: .cascade, inverse: \Payment.member)
    var payments: [Payment]

    @Relationship(deleteRule: .cascade, inverse: \Booking.member)
    var bookings: [Booking]

    init(
        id: UUID = UUID(),
        firstName: String,
        lastName: String,
        phone: String = "",
        email: String = "",
        birthDate: Date? = nil,
        taxCode: String = "",
        cardCode: String = "",
        photoData: Data? = nil,
        isActive: Bool = true,
        allowedLocationIDs: [UUID] = [],
        gdprConsent: Bool = false,
        marketingConsent: Bool = false,
        notes: String = "",
        createdAt: Date = .now,
        memberships: [Membership] = [],
        checkIns: [CheckIn] = [],
        payments: [Payment] = [],
        bookings: [Booking] = []
    ) {
        self.id = id
        self.firstName = firstName
        self.lastName = lastName
        self.phone = phone
        self.email = email
        self.birthDate = birthDate
        self.taxCode = taxCode
        self.cardCode = cardCode
        self.photoData = photoData
        self.isActive = isActive
        self.allowedLocationIDs = allowedLocationIDs
        self.gdprConsent = gdprConsent
        self.marketingConsent = marketingConsent
        self.notes = notes
        self.createdAt = createdAt
        self.memberships = memberships
        self.checkIns = checkIns
        self.payments = payments
        self.bookings = bookings
    }

    var fullName: String {
        "\(firstName) \(lastName)".trimmingCharacters(in: .whitespaces)
    }

    var initials: String {
        let parts = [firstName, lastName].filter { !$0.isEmpty }
        let letters = parts.compactMap { $0.first }.map(String.init).joined()
        return letters.isEmpty ? "?" : letters.uppercased()
    }

    var activeMembership: Membership? {
        memberships
            .filter { $0.isUsable }
            .sorted { lhs, rhs in
                (lhs.endDate ?? .distantFuture) < (rhs.endDate ?? .distantFuture)
            }
            .first
    }

    var hasActiveMembership: Bool {
        activeMembership != nil
    }

    var latestCheckIn: CheckIn? {
        checkIns.sorted { $0.date > $1.date }.first
    }

    func canAccess(locationID: UUID) -> Bool {
        allowedLocationIDs.isEmpty || allowedLocationIDs.contains(locationID)
    }

    func membership(validFor locationID: UUID) -> Membership? {
        memberships
            .filter { $0.isUsable && $0.isValid(for: locationID) }
            .sorted { ($0.endDate ?? .distantFuture) < ($1.endDate ?? .distantFuture) }
            .first
    }
}

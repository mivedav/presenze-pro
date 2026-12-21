import Foundation
import SwiftData

@Model
final class Location {
    var id: UUID
    var name: String
    var address: String
    var city: String
    var postalCode: String
    var phone: String
    var email: String
    var colorHex: String
    var openingHours: String
    var singleEntryPrice: Double
    var isActive: Bool
    var createdAt: Date

    @Relationship(deleteRule: .cascade, inverse: \Room.location)
    var rooms: [Room]

    init(
        id: UUID = UUID(),
        name: String,
        address: String = "",
        city: String = "",
        postalCode: String = "",
        phone: String = "",
        email: String = "",
        colorHex: String = "#0E7C6B",
        openingHours: String = "Lun-Ven 07:00-22:00",
        singleEntryPrice: Double = 10,
        isActive: Bool = true,
        createdAt: Date = .now,
        rooms: [Room] = []
    ) {
        self.id = id
        self.name = name
        self.address = address
        self.city = city
        self.postalCode = postalCode
        self.phone = phone
        self.email = email
        self.colorHex = colorHex
        self.openingHours = openingHours
        self.singleEntryPrice = singleEntryPrice
        self.isActive = isActive
        self.createdAt = createdAt
        self.rooms = rooms
    }

    var fullAddress: String {
        [address, postalCode, city]
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: ", ")
    }
}

@Model
final class Room {
    var id: UUID
    var name: String
    var capacity: Int
    var location: Location?

    init(id: UUID = UUID(), name: String, capacity: Int = 12, location: Location? = nil) {
        self.id = id
        self.name = name
        self.capacity = capacity
        self.location = location
    }
}

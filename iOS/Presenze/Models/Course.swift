import Foundation
import SwiftData

@Model
final class Instructor {
    var id: UUID
    var firstName: String
    var lastName: String
    var phone: String
    var email: String
    var colorHex: String
    var locationIDs: [UUID]
    var isActive: Bool
    var notes: String
    var createdAt: Date

    init(
        id: UUID = UUID(),
        firstName: String,
        lastName: String,
        phone: String = "",
        email: String = "",
        colorHex: String = "#2563EB",
        locationIDs: [UUID] = [],
        isActive: Bool = true,
        notes: String = "",
        createdAt: Date = .now
    ) {
        self.id = id
        self.firstName = firstName
        self.lastName = lastName
        self.phone = phone
        self.email = email
        self.colorHex = colorHex
        self.locationIDs = locationIDs
        self.isActive = isActive
        self.notes = notes
        self.createdAt = createdAt
    }

    var fullName: String {
        "\(firstName) \(lastName)".trimmingCharacters(in: .whitespaces)
    }

    var initials: String {
        let parts = [firstName, lastName].filter { !$0.isEmpty }
        let letters = parts.compactMap { $0.first }.map(String.init).joined()
        return letters.isEmpty ? "?" : letters.uppercased()
    }
}

@Model
final class Course {
    var id: UUID
    var name: String
    var details: String
    var colorHex: String
    var location: Location?
    var room: Room?
    var instructor: Instructor?
    var capacity: Int
    var durationMinutes: Int
    var weekday: Int
    var startHour: Int
    var startMinute: Int
    var isActive: Bool
    var createdAt: Date

    @Relationship(deleteRule: .cascade, inverse: \CourseSession.course)
    var sessions: [CourseSession]

    init(
        id: UUID = UUID(),
        name: String,
        details: String = "",
        colorHex: String = "#2563EB",
        location: Location? = nil,
        room: Room? = nil,
        instructor: Instructor? = nil,
        capacity: Int = 12,
        durationMinutes: Int = 60,
        weekday: Int = 2,
        startHour: Int = 18,
        startMinute: Int = 0,
        isActive: Bool = true,
        createdAt: Date = .now,
        sessions: [CourseSession] = []
    ) {
        self.id = id
        self.name = name
        self.details = details
        self.colorHex = colorHex
        self.location = location
        self.room = room
        self.instructor = instructor
        self.capacity = capacity
        self.durationMinutes = durationMinutes
        self.weekday = weekday
        self.startHour = startHour
        self.startMinute = startMinute
        self.isActive = isActive
        self.createdAt = createdAt
        self.sessions = sessions
    }

    var scheduleDescription: String {
        let day = Date.weekdayName(for: weekday)
        return "\(day) · \(String(format: "%02d:%02d", startHour, startMinute))"
    }

    var upcomingSessions: [CourseSession] {
        sessions
            .filter { !$0.isCancelled && $0.startDate >= Calendar.current.startOfDay(for: .now) }
            .sorted { $0.startDate < $1.startDate }
    }
}

@Model
final class CourseSession {
    var id: UUID
    var startDate: Date
    var endDate: Date
    var course: Course?
    var room: Room?
    var instructor: Instructor?
    var capacityOverride: Int?
    var isCancelled: Bool
    var notes: String

    @Relationship(deleteRule: .cascade, inverse: \Booking.session)
    var bookings: [Booking]

    init(
        id: UUID = UUID(),
        startDate: Date,
        endDate: Date,
        course: Course? = nil,
        room: Room? = nil,
        instructor: Instructor? = nil,
        capacityOverride: Int? = nil,
        isCancelled: Bool = false,
        notes: String = "",
        bookings: [Booking] = []
    ) {
        self.id = id
        self.startDate = startDate
        self.endDate = endDate
        self.course = course
        self.room = room
        self.instructor = instructor
        self.capacityOverride = capacityOverride
        self.isCancelled = isCancelled
        self.notes = notes
        self.bookings = bookings
    }

    var title: String {
        course?.name ?? "Corso"
    }

    var effectiveCapacity: Int {
        capacityOverride ?? course?.capacity ?? room?.capacity ?? 0
    }

    var confirmedBookings: [Booking] {
        bookings.filter { $0.status == .confirmed || $0.status == .attended }
    }

    var waitlistBookings: [Booking] {
        bookings
            .filter { $0.status == .waitlist }
            .sorted { $0.createdAt < $1.createdAt }
    }

    var activeBookings: [Booking] {
        bookings.filter { $0.status.isActive }
    }

    var isFull: Bool {
        confirmedBookings.count >= effectiveCapacity
    }

    var occupancyText: String {
        "\(confirmedBookings.count)/\(effectiveCapacity)"
    }

    var timeRange: String {
        "\(startDate.shortTime)–\(endDate.shortTime)"
    }
}

@Model
final class Booking {
    var id: UUID
    var createdAt: Date
    var status: BookingStatus
    var session: CourseSession?
    var member: Member?
    var note: String

    init(
        id: UUID = UUID(),
        createdAt: Date = .now,
        status: BookingStatus = .confirmed,
        session: CourseSession? = nil,
        member: Member? = nil,
        note: String = ""
    ) {
        self.id = id
        self.createdAt = createdAt
        self.status = status
        self.session = session
        self.member = member
        self.note = note
    }
}

@Model
final class StaffUser {
    var id: UUID
    var name: String
    var role: StaffRole
    var locationID: UUID?
    var isActive: Bool
    var createdAt: Date

    init(
        id: UUID = UUID(),
        name: String,
        role: StaffRole = .receptionist,
        locationID: UUID? = nil,
        isActive: Bool = true,
        createdAt: Date = .now
    ) {
        self.id = id
        self.name = name
        self.role = role
        self.locationID = locationID
        self.isActive = isActive
        self.createdAt = createdAt
    }
}

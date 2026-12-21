import Foundation
import SwiftData

struct SchedulingService {
    static func generateSessions(for course: Course, weeks: Int, context: ModelContext) -> Int {
        guard course.isActive else { return 0 }
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        var createdStarts: [Date] = []
        var created = 0

        for weekOffset in 0..<max(weeks, 1) {
            guard let weekDate = calendar.date(byAdding: .weekOfYear, value: weekOffset, to: today) else { continue }
            var components = calendar.dateComponents([.yearForWeekOfYear, .weekOfYear], from: weekDate)
            components.weekday = course.weekday
            guard let day = calendar.date(from: components),
                  let start = calendar.date(bySettingHour: course.startHour, minute: course.startMinute, second: 0, of: day) else {
                continue
            }
            guard start >= today else { continue }
            guard !course.sessions.contains(where: { calendar.isDate($0.startDate, inSameDayAs: start) }) else { continue }
            guard !createdStarts.contains(where: { calendar.isDate($0, inSameDayAs: start) }) else { continue }

            let end = calendar.date(byAdding: .minute, value: course.durationMinutes, to: start) ?? start
            let issues = conflicts(
                start: start,
                end: end,
                roomID: course.room?.id,
                instructorID: course.instructor?.id,
                excluding: nil,
                context: context
            )
            guard issues.isEmpty else { continue }

            let session = CourseSession(
                startDate: start,
                endDate: end,
                course: course,
                room: course.room,
                instructor: course.instructor
            )
            context.insert(session)
            createdStarts.append(start)
            created += 1
        }

        try? context.save()
        return created
    }

    static func conflicts(
        start: Date,
        end: Date,
        roomID: UUID?,
        instructorID: UUID?,
        excluding: UUID?,
        context: ModelContext
    ) -> [String] {
        let descriptor = FetchDescriptor<CourseSession>()
        let sessions = (try? context.fetch(descriptor)) ?? []
        var issues: [String] = []

        for session in sessions {
            guard !session.isCancelled else { continue }
            if let excluding, session.id == excluding { continue }
            guard start < session.endDate && end > session.startDate else { continue }

            if let roomID, session.room?.id == roomID {
                issues.append("Sala già occupata da \(session.title) (\(session.timeRange)).")
            }
            if let instructorID, session.instructor?.id == instructorID {
                let name = session.instructor?.fullName ?? "Istruttore"
                issues.append("\(name) è già impegnato in \(session.title) (\(session.timeRange)).")
            }
        }
        return issues
    }

    static func memberConflict(member: Member, start: Date, end: Date) -> CourseSession? {
        member.bookings.first { booking in
            guard booking.status.isActive, let session = booking.session, !session.isCancelled else { return false }
            return start < session.endDate && end > session.startDate
        }?.session
    }

    @discardableResult
    static func createSession(
        course: Course,
        startDate: Date,
        room: Room?,
        instructor: Instructor?,
        capacity: Int?,
        notes: String,
        context: ModelContext
    ) throws -> CourseSession {
        let calendar = Calendar.current
        let endDate = calendar.date(byAdding: .minute, value: course.durationMinutes, to: startDate) ?? startDate
        let issues = conflicts(
            start: startDate,
            end: endDate,
            roomID: room?.id,
            instructorID: instructor?.id,
            excluding: nil,
            context: context
        )
        if let first = issues.first {
            throw AppError.conflict(first)
        }

        let session = CourseSession(
            startDate: startDate,
            endDate: endDate,
            course: course,
            room: room,
            instructor: instructor,
            capacityOverride: capacity,
            notes: notes
        )
        context.insert(session)
        try context.save()
        return session
    }

    @discardableResult
    static func book(member: Member, session: CourseSession, context: ModelContext) throws -> Booking {
        guard !session.isCancelled else {
            throw AppError.generic("La lezione è stata annullata.")
        }
        if let conflict = memberConflict(member: member, start: session.startDate, end: session.endDate) {
            throw AppError.conflict(
                "\(member.fullName) è già prenotato in \(conflict.title) alle \(conflict.startDate.shortTime)."
            )
        }
        let alreadyBooked = session.bookings.contains {
            $0.member?.id == member.id && $0.status.isActive
        }
        if alreadyBooked {
            throw AppError.generic("Prenotazione già presente per questa lezione.")
        }

        let status: BookingStatus = session.isFull ? .waitlist : .confirmed
        let booking = Booking(status: status, session: session, member: member)
        context.insert(booking)
        try context.save()
        return booking
    }

    static func cancel(booking: Booking, context: ModelContext) {
        let wasConfirmed = booking.status == .confirmed || booking.status == .attended
        booking.status = .cancelled
        if wasConfirmed, let session = booking.session,
           let next = session.waitlistBookings.first,
           session.confirmedBookings.count < session.effectiveCapacity {
            next.status = .confirmed
        }
        try? context.save()
    }

    static func markAttended(_ booking: Booking, context: ModelContext) {
        booking.status = .attended
        try? context.save()
    }

    static func markNoShow(_ booking: Booking, context: ModelContext) {
        booking.status = .noShow
        try? context.save()
    }
}

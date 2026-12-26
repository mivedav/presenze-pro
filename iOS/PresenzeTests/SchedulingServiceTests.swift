import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class SchedulingServiceTests: XCTestCase {
    private var context: ModelContext!
    private var calendar: Calendar { Calendar.current }

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    // MARK: - Helpers

    private func makeRoom(name: String = "Sala 1", capacity: Int = 10, location: Location) -> Room {
        let room = Room(name: name, capacity: capacity, location: location)
        context.insert(room)
        return room
    }

    private func makeInstructor(first: String = "Luca", last: String = "Verdi") -> Instructor {
        let instructor = Instructor(firstName: first, lastName: last)
        context.insert(instructor)
        return instructor
    }

    private func makeCourse(
        name: String = "Yoga",
        location: Location,
        room: Room?,
        instructor: Instructor?,
        capacity: Int = 10,
        duration: Int = 60,
        weekday: Int,
        hour: Int,
        minute: Int = 0
    ) -> Course {
        let course = Course(
            name: name,
            location: location,
            room: room,
            instructor: instructor,
            capacity: capacity,
            durationMinutes: duration,
            weekday: weekday,
            startHour: hour,
            startMinute: minute
        )
        context.insert(course)
        return course
    }

    /// Restituisce una data futura (domani alle 10:00) sicura per i test.
    private func tomorrowAt(hour: Int, minute: Int = 0) -> Date {
        let tomorrow = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: .now)) ?? .now
        return calendar.date(bySettingHour: hour, minute: minute, second: 0, of: tomorrow) ?? tomorrow
    }

    // MARK: - Tests

    func testGenerateSessionsCreatesFutureSessionsAndIsIdempotent() throws {
        let location = TestSupport.makeLocation(context: context)
        let room = makeRoom(location: location)
        let course = makeCourse(location: location, room: room, instructor: nil, weekday: 3, hour: 18, minute: 30)

        let created = SchedulingService.generateSessions(for: course, weeks: 4, context: context)
        XCTAssertGreaterThanOrEqual(created, 3)
        XCTAssertLessThanOrEqual(created, 4)
        XCTAssertEqual(course.sessions.count, created)

        for session in course.sessions {
            XCTAssertGreaterThan(session.startDate, .now)
            XCTAssertEqual(session.endDate.timeIntervalSince(session.startDate), 60 * 60, accuracy: 0.5)
            XCTAssertEqual(calendar.component(.weekday, from: session.startDate), 3)
            XCTAssertEqual(calendar.component(.hour, from: session.startDate), 18)
            XCTAssertEqual(calendar.component(.minute, from: session.startDate), 30)
            XCTAssertEqual(session.room?.id, room.id)
        }

        let secondRun = SchedulingService.generateSessions(for: course, weeks: 4, context: context)
        XCTAssertEqual(secondRun, 0)
    }

    func testGenerateSessionsSkipsInactiveCourse() {
        let location = TestSupport.makeLocation(context: context)
        let course = makeCourse(location: location, room: nil, instructor: nil, weekday: 2, hour: 10)
        course.isActive = false

        XCTAssertEqual(SchedulingService.generateSessions(for: course, weeks: 4, context: context), 0)
        XCTAssertTrue(course.sessions.isEmpty)
    }

    func testCreateSessionDetectsRoomConflict() throws {
        let location = TestSupport.makeLocation(context: context)
        let room = makeRoom(location: location)
        let course = makeCourse(name: "Yoga", location: location, room: room, instructor: nil, weekday: 2, hour: 10)
        let start = tomorrowAt(hour: 10)

        _ = try SchedulingService.createSession(
            course: course,
            startDate: start,
            room: room,
            instructor: nil,
            capacity: nil,
            notes: "",
            context: context
        )

        let overlapping = calendar.date(byAdding: .minute, value: 30, to: start) ?? start
        XCTAssertThrowsError(
            try SchedulingService.createSession(
                course: course,
                startDate: overlapping,
                room: room,
                instructor: nil,
                capacity: nil,
                notes: "",
                context: context
            )
        ) { error in
            guard let appError = error as? AppError, case .conflict = appError else {
                return XCTFail("Atteso AppError.conflict, ricevuto \(error)")
            }
        }
    }

    func testConflictsDetectsInstructorDoubleBooking() throws {
        let location = TestSupport.makeLocation(context: context)
        let roomA = makeRoom(name: "Sala A", location: location)
        let roomB = makeRoom(name: "Sala B", location: location)
        let instructor = makeInstructor()
        let yoga = makeCourse(name: "Yoga", location: location, room: roomA, instructor: instructor, weekday: 2, hour: 10)
        let pilates = makeCourse(name: "Pilates", location: location, room: roomB, instructor: instructor, weekday: 2, hour: 10)
        let start = tomorrowAt(hour: 10)
        let end = calendar.date(byAdding: .minute, value: 60, to: start) ?? start

        _ = try SchedulingService.createSession(
            course: yoga,
            startDate: start,
            room: roomA,
            instructor: instructor,
            capacity: nil,
            notes: "",
            context: context
        )

        let issues = SchedulingService.conflicts(
            start: start,
            end: end,
            roomID: roomB.id,
            instructorID: instructor.id,
            excluding: nil,
            context: context
        )
        XCTAssertFalse(issues.isEmpty)
        XCTAssertTrue(issues.contains { $0.contains("Sala A") || $0.contains("Yoga") || $0.contains("Istruttore") || $0.contains("Luca") })

        // La stessa lezione esclusa dal controllo non genera conflitti.
        let existing = try XCTUnwrap(yoga.sessions.first)
        XCTAssertTrue(
            SchedulingService.conflicts(
                start: start,
                end: end,
                roomID: roomA.id,
                instructorID: instructor.id,
                excluding: existing.id,
                context: context
            ).isEmpty
        )

        XCTAssertThrowsError(
            try SchedulingService.createSession(
                course: pilates,
                startDate: start,
                room: roomB,
                instructor: instructor,
                capacity: nil,
                notes: "",
                context: context
            )
        )
    }

    func testBookingRespectsCapacityAndWaitlistPromotion() throws {
        let location = TestSupport.makeLocation(context: context)
        let room = makeRoom(location: location)
        let course = makeCourse(location: location, room: room, instructor: nil, capacity: 5, weekday: 2, hour: 10)
        let session = try SchedulingService.createSession(
            course: course,
            startDate: tomorrowAt(hour: 10),
            room: room,
            instructor: nil,
            capacity: 1,
            notes: "",
            context: context
        )
        let first = TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-0001", context: context)
        let second = TestSupport.makeMember(first: "Bruno", last: "Neri", cardCode: "T-0002", context: context)

        let booking1 = try SchedulingService.book(member: first, session: session, context: context)
        XCTAssertEqual(booking1.status, .confirmed)
        XCTAssertTrue(session.isFull)
        XCTAssertEqual(session.effectiveCapacity, 1)

        let booking2 = try SchedulingService.book(member: second, session: session, context: context)
        XCTAssertEqual(booking2.status, .waitlist)
        XCTAssertEqual(session.waitlistBookings.count, 1)

        // Prenotazione duplicata rifiutata.
        XCTAssertThrowsError(try SchedulingService.book(member: second, session: session, context: context))

        // L'annullamento del confermato promuove il primo in lista d'attesa.
        SchedulingService.cancel(booking: booking1, context: context)
        XCTAssertEqual(booking1.status, .cancelled)
        XCTAssertEqual(booking2.status, .confirmed)
        XCTAssertEqual(session.confirmedBookings.count, 1)
        XCTAssertTrue(session.waitlistBookings.isEmpty)
    }

    func testMemberCannotBeBookedInOverlappingSessions() throws {
        let location = TestSupport.makeLocation(context: context)
        let roomA = makeRoom(name: "Sala A", location: location)
        let roomB = makeRoom(name: "Sala B", location: location)
        let courseA = makeCourse(name: "Yoga", location: location, room: roomA, instructor: nil, weekday: 2, hour: 10)
        let courseB = makeCourse(name: "Pilates", location: location, room: roomB, instructor: nil, weekday: 2, hour: 10)
        let start = tomorrowAt(hour: 10)
        let sessionA = try SchedulingService.createSession(
            course: courseA,
            startDate: start,
            room: roomA,
            instructor: nil,
            capacity: nil,
            notes: "",
            context: context
        )
        let overlappingStart = calendar.date(byAdding: .minute, value: 30, to: start) ?? start
        let sessionB = try SchedulingService.createSession(
            course: courseB,
            startDate: overlappingStart,
            room: roomB,
            instructor: nil,
            capacity: nil,
            notes: "",
            context: context
        )

        let member = TestSupport.makeMember(context: context)
        _ = try SchedulingService.book(member: member, session: sessionA, context: context)

        XCTAssertThrowsError(try SchedulingService.book(member: member, session: sessionB, context: context)) { error in
            guard let appError = error as? AppError, case .conflict = appError else {
                return XCTFail("Atteso AppError.conflict, ricevuto \(error)")
            }
        }
    }

    func testMarkAttendedAndNoShow() throws {
        let location = TestSupport.makeLocation(context: context)
        let room = makeRoom(location: location)
        let course = makeCourse(location: location, room: room, instructor: nil, weekday: 2, hour: 10)
        let session = try SchedulingService.createSession(
            course: course,
            startDate: tomorrowAt(hour: 10),
            room: room,
            instructor: nil,
            capacity: nil,
            notes: "",
            context: context
        )
        let first = TestSupport.makeMember(first: "Anna", last: "Bianchi", cardCode: "T-0001", context: context)
        let second = TestSupport.makeMember(first: "Bruno", last: "Neri", cardCode: "T-0002", context: context)
        let booking1 = try SchedulingService.book(member: first, session: session, context: context)
        let booking2 = try SchedulingService.book(member: second, session: session, context: context)

        SchedulingService.markAttended(booking1, context: context)
        SchedulingService.markNoShow(booking2, context: context)

        XCTAssertEqual(booking1.status, .attended)
        XCTAssertEqual(booking2.status, .noShow)
        XCTAssertEqual(session.confirmedBookings.count, 1)
        XCTAssertFalse(session.isFull)
    }

    func testCancelledSessionRejectsBookings() throws {
        let location = TestSupport.makeLocation(context: context)
        let course = makeCourse(location: location, room: nil, instructor: nil, weekday: 2, hour: 10)
        let session = try SchedulingService.createSession(
            course: course,
            startDate: tomorrowAt(hour: 10),
            room: nil,
            instructor: nil,
            capacity: nil,
            notes: "",
            context: context
        )
        session.isCancelled = true
        let member = TestSupport.makeMember(context: context)

        XCTAssertThrowsError(try SchedulingService.book(member: member, session: session, context: context))
    }
}

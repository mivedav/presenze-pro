import Foundation
import SwiftData
import XCTest
@testable import Presenze

final class CourseExcelServiceTests: XCTestCase {
    private var context: ModelContext!

    override func setUpWithError() throws {
        context = try TestSupport.makeContext()
    }

    override func tearDownWithError() throws {
        context = nil
    }

    @discardableResult
    private func makeFixture() throws -> (locationA: Location, locationB: Location, yogaA: Course, pilatesB: Course, yogaB: Course) {
        let locationA = TestSupport.makeLocation(name: "Sede Centro", context: context)
        let locationB = TestSupport.makeLocation(name: "Sede Nord", context: context)
        let roomA = Room(name: "Sala Yoga", capacity: 10, location: locationA)
        let roomB = Room(name: "Sala Pilates", capacity: 8, location: locationB)
        context.insert(roomA)
        context.insert(roomB)
        let marco = Instructor(
            firstName: "Marco",
            lastName: "Rossi",
            phone: "333111",
            email: "marco@example.it"
        )
        let giulia = Instructor(
            firstName: "Giulia",
            lastName: "Bianchi",
            phone: "333222",
            email: "giulia@example.it"
        )
        context.insert(marco)
        context.insert(giulia)

        let yogaA = Course(
            name: "Yoga",
            details: "Yoga dolce",
            location: locationA,
            room: roomA,
            instructor: marco,
            capacity: 8,
            durationMinutes: 60,
            weekday: 2,
            startHour: 18,
            startMinute: 30
        )
        let pilatesB = Course(
            name: "Pilates",
            location: locationB,
            room: roomB,
            instructor: giulia,
            capacity: 6,
            durationMinutes: 50,
            weekday: 3,
            startHour: 19,
            startMinute: 0
        )
        let yogaB = Course(
            name: "Yoga",
            location: locationB,
            room: roomB,
            instructor: giulia,
            capacity: 10,
            durationMinutes: 75,
            weekday: 4,
            startHour: 10,
            startMinute: 0,
            isActive: false
        )
        context.insert(yogaA)
        context.insert(pilatesB)
        context.insert(yogaB)

        let dayStart = Date.now.startOfDay
        let sessionFuture = CourseSession(
            startDate: dayStart.addingTimeInterval(86_400 + 18 * 3_600 + 30 * 60),
            endDate: dayStart.addingTimeInterval(86_400 + 19 * 3_600 + 30 * 60),
            course: yogaA,
            room: roomA,
            instructor: marco
        )
        let sessionPast = CourseSession(
            startDate: dayStart.addingTimeInterval(-2 * 86_400),
            endDate: dayStart.addingTimeInterval(-2 * 86_400 + 3_600),
            course: yogaA,
            room: roomA,
            instructor: marco
        )
        let sessionCancelled = CourseSession(
            startDate: dayStart.addingTimeInterval(2 * 86_400),
            endDate: dayStart.addingTimeInterval(2 * 86_400 + 3_600),
            course: yogaA,
            room: roomA,
            instructor: marco,
            isCancelled: true
        )
        let sessionPilates = CourseSession(
            startDate: dayStart.addingTimeInterval(86_400 + 19 * 3_600),
            endDate: dayStart.addingTimeInterval(86_400 + 20 * 3_600),
            course: pilatesB,
            room: roomB,
            instructor: giulia,
            capacityOverride: 5
        )
        context.insert(sessionFuture)
        context.insert(sessionPast)
        context.insert(sessionCancelled)
        context.insert(sessionPilates)

        let m1 = TestSupport.makeMember(first: "A", last: "Uno", cardCode: "T-1", context: context)
        let m2 = TestSupport.makeMember(first: "B", last: "Due", cardCode: "T-2", context: context)
        let m3 = TestSupport.makeMember(first: "C", last: "Tre", cardCode: "T-3", context: context)
        let bookings: [Booking] = [
            Booking(status: .confirmed, session: sessionFuture, member: m1),
            Booking(status: .attended, session: sessionFuture, member: m2),
            Booking(status: .waitlist, session: sessionFuture, member: m3),
            Booking(status: .cancelled, session: sessionFuture, member: m1),
            Booking(status: .confirmed, session: sessionPast, member: m1),
            Booking(status: .confirmed, session: sessionPilates, member: m1)
        ]
        for booking in bookings {
            context.insert(booking)
        }
        try context.save()
        return (locationA, locationB, yogaA, pilatesB, yogaB)
    }

    func testExportByLocationGroupsAndStats() throws {
        try makeFixture()
        let bytes = try CourseExcelService.export(context: context, groupBy: .location, at: .now)
        let sheets = try XlsxReader.read(bytes)
        XCTAssertEqual(sheets.map(\.name), ["Corsi", "Riepilogo"])
        let courseRows = sheets[0].rows
        let header = courseRows[0]
        func idx(_ name: String) -> Int {
            header.firstIndex(of: name) ?? -1
        }
        XCTAssertEqual(courseRows.count, 4)
        XCTAssertEqual(courseRows[1][idx("Sede")], "Sede Centro")
        XCTAssertEqual(courseRows[1][idx("Disciplina")], "Yoga")
        XCTAssertEqual(courseRows[1][idx("Istruttore")], "Marco Rossi")
        XCTAssertEqual(courseRows[1][idx("Sala")], "Sala Yoga")
        XCTAssertEqual(courseRows[1][idx("Giorno")], "Lunedì")
        XCTAssertEqual(courseRows[1][idx("Orario")], "18:30")
        XCTAssertEqual(courseRows[1][idx("Durata (min)")], "60")
        XCTAssertEqual(courseRows[1][idx("Lezioni future")], "1")
        XCTAssertEqual(courseRows[1][idx("Prenotati")], "2")
        XCTAssertEqual(courseRows[1][idx("Lista d'attesa")], "1")
        XCTAssertEqual(courseRows[1][idx("Posti disponibili totali")], "8")
        XCTAssertEqual(courseRows[1][idx("Occupazione media (%)")], "25")
        XCTAssertTrue(courseRows[1][idx("Prossima lezione")].contains("18:30"))

        XCTAssertEqual(courseRows[2][idx("Sede")], "Sede Nord")
        XCTAssertEqual(courseRows[2][idx("Disciplina")], "Pilates")
        XCTAssertEqual(courseRows[2][idx("Posti disponibili totali")], "5")
        XCTAssertEqual(courseRows[2][idx("Occupazione media (%)")], "20")
        XCTAssertEqual(courseRows[3][idx("Sede")], "Sede Nord")
        XCTAssertEqual(courseRows[3][idx("Disciplina")], "Yoga")
        XCTAssertEqual(courseRows[3][idx("Stato")], "Disattivo")
        XCTAssertEqual(courseRows[3][idx("Lezioni future")], "0")

        let summary = sheets[1].rows
        XCTAssertEqual(summary[0][0], "Sede")
        XCTAssertEqual(summary.count, 3)
        XCTAssertEqual(summary[1][0], "Sede Centro")
        XCTAssertEqual(summary[1][1], "1")
        XCTAssertEqual(summary[1][2], "1")
        XCTAssertEqual(summary[1][3], "1")
        XCTAssertEqual(summary[1][4], "2")
        XCTAssertEqual(summary[1][5], "1")
        XCTAssertEqual(summary[1][6], "8")
        XCTAssertEqual(summary[1][7], "25")
        XCTAssertEqual(summary[2][0], "Sede Nord")
        XCTAssertEqual(summary[2][1], "2")
        XCTAssertEqual(summary[2][2], "1")
        XCTAssertEqual(summary[2][3], "1")
        XCTAssertEqual(summary[2][4], "1")
        XCTAssertEqual(summary[2][5], "0")
        XCTAssertEqual(summary[2][6], "5")
        XCTAssertEqual(summary[2][7], "20")
    }

    func testExportByDisciplineAndInstructor() throws {
        try makeFixture()
        let byDiscipline = try XlsxReader.read(try CourseExcelService.export(context: context, groupBy: .discipline, at: .now))
        let disciplineRows = byDiscipline[0].rows
        XCTAssertEqual(disciplineRows[1][1], "Pilates")
        XCTAssertEqual(disciplineRows[2][1], "Yoga")
        XCTAssertEqual(disciplineRows[2][0], "Sede Centro")
        XCTAssertEqual(disciplineRows[3][1], "Yoga")
        XCTAssertEqual(disciplineRows[3][0], "Sede Nord")
        let disciplineSummary = byDiscipline[1].rows
        XCTAssertEqual(disciplineSummary[0][0], "Disciplina")
        XCTAssertEqual(disciplineSummary[1][0], "Pilates")
        XCTAssertEqual(disciplineSummary[2][0], "Yoga")
        XCTAssertEqual(disciplineSummary[2][4], "2")
        XCTAssertEqual(disciplineSummary[2][6], "8")

        let byInstructor = try XlsxReader.read(try CourseExcelService.export(context: context, groupBy: .instructor, at: .now))
        let instructorRows = byInstructor[0].rows
        XCTAssertEqual(instructorRows[1][2], "Giulia Bianchi")
        XCTAssertEqual(instructorRows[2][2], "Giulia Bianchi")
        XCTAssertEqual(instructorRows[3][2], "Marco Rossi")
        let summary = byInstructor[1].rows
        XCTAssertEqual(summary[0][0], "Istruttore")
        XCTAssertEqual(summary[1][0], "Giulia Bianchi")
        XCTAssertEqual(summary[1][1], "2")
        XCTAssertEqual(summary[2][0], "Marco Rossi")
        XCTAssertEqual(summary[2][1], "1")
    }
}

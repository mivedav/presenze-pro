import Foundation
import SwiftData

enum CourseExportGroup: String, CaseIterable, Identifiable {
    case location
    case discipline
    case instructor

    var id: String { rawValue }

    var label: String {
        switch self {
        case .location: return "Sede"
        case .discipline: return "Disciplina"
        case .instructor: return "Istruttore"
        }
    }

    var fileSlug: String {
        switch self {
        case .location: return "sede"
        case .discipline: return "disciplina"
        case .instructor: return "istruttore"
        }
    }
}

/**
 Export Excel dell'elenco corsi raggruppato/suddiviso per sede, disciplina (nome corso)
 o istruttore. Il foglio "Corsi" contiene una riga per corso con orari, stato,
 prossima lezione, lezioni future, prenotati, lista d'attesa e occupazione media.
 Il foglio "Riepilogo" aggrega i dati per gruppo scelto.
 */
enum CourseExcelService {

    static let sheetCourses = "Corsi"
    static let sheetSummary = "Riepilogo"

    static let headers: [String] = [
        "Sede", "Disciplina", "Istruttore", "Sala", "Giorno", "Orario", "Durata (min)", "Capienza", "Stato",
        "Prossima lezione", "Lezioni future", "Prenotati", "Lista d'attesa", "Posti disponibili totali",
        "Occupazione media (%)", "Telefono istruttore", "Email istruttore", "Note"
    ]

    private static let italianLocale = Locale(identifier: "it_IT")

    private struct CourseRow {
        let course: Course
        let locationName: String
        let discipline: String
        let instructorName: String
        let instructorPhone: String
        let instructorEmail: String
        let roomName: String
        let upcomingSessions: Int
        let nextLesson: String
        let booked: Int
        let waitlist: Int
        let capacity: Int

        var occupancyPercent: Int {
            guard capacity > 0 else { return 0 }
            return Int((Double(booked) / Double(capacity) * 100.0).rounded())
        }
    }

    static func export(context: ModelContext, groupBy: CourseExportGroup, at: Date = .now) throws -> Data {
        let courses = try context.fetch(FetchDescriptor<Course>())
        let todayStart = at.startOfDay

        let rows: [CourseRow] = courses.map { course in
            let instructor = course.instructor
            let instructorName = (instructor?.fullName.trimmed.isEmpty == false)
                ? (instructor?.fullName ?? "")
                : "Istruttore da definire"
            let upcoming = course.sessions
                .filter { !$0.isCancelled && $0.startDate >= todayStart }
                .sorted { $0.startDate < $1.startDate }
            let booked = upcoming.reduce(0) { $0 + $1.confirmedBookings.count }
            let waitlist = upcoming.reduce(0) { $0 + $1.waitlistBookings.count }
            let capacity = upcoming.reduce(0) { $0 + $1.effectiveCapacity }
            let nextLesson: String
            if let first = upcoming.first {
                nextLesson = "\(first.startDate.shortDate) \(first.startDate.shortTime)"
            } else {
                nextLesson = ""
            }
            return CourseRow(
                course: course,
                locationName: course.location?.name ?? "Tutte le sedi",
                discipline: course.name,
                instructorName: instructorName,
                instructorPhone: instructor?.phone ?? "",
                instructorEmail: instructor?.email ?? "",
                roomName: course.room?.name ?? "Sala da definire",
                upcomingSessions: upcoming.count,
                nextLesson: nextLesson,
                booked: booked,
                waitlist: waitlist,
                capacity: capacity
            )
        }

        func groupName(_ row: CourseRow) -> String {
            switch groupBy {
            case .location: return row.locationName
            case .discipline: return row.discipline
            case .instructor: return row.instructorName
            }
        }

        func lower(_ value: String) -> String {
            value.lowercased(with: italianLocale)
        }

        let sortedRows = rows.sorted { lhs, rhs in
            let leftGroup = lower(groupName(lhs))
            let rightGroup = lower(groupName(rhs))
            if leftGroup != rightGroup { return leftGroup < rightGroup }
            let leftLocation = lower(lhs.locationName)
            let rightLocation = lower(rhs.locationName)
            if leftLocation != rightLocation { return leftLocation < rightLocation }
            let leftDiscipline = lower(lhs.discipline)
            let rightDiscipline = lower(rhs.discipline)
            if leftDiscipline != rightDiscipline { return leftDiscipline < rightDiscipline }
            let leftInstructor = lower(lhs.instructorName)
            let rightInstructor = lower(rhs.instructorName)
            if leftInstructor != rightInstructor { return leftInstructor < rightInstructor }
            if lhs.course.weekday != rhs.course.weekday { return lhs.course.weekday < rhs.course.weekday }
            if lhs.course.startHour != rhs.course.startHour { return lhs.course.startHour < rhs.course.startHour }
            return lhs.course.startMinute < rhs.course.startMinute
        }

        var courseSheetRows: [[XlsxCell]] = [headers.map { .text($0) }]
        for row in sortedRows {
            let course = row.course
            let time = String(format: "%02d:%02d", course.startHour, course.startMinute)
            courseSheetRows.append([
                .text(row.locationName),
                .text(row.discipline),
                .text(row.instructorName),
                .text(row.roomName),
                .text(Date.weekdayName(for: course.weekday)),
                .text(time),
                .int(course.durationMinutes),
                .int(course.capacity),
                .text(course.isActive ? "Attivo" : "Disattivo"),
                .text(row.nextLesson),
                .int(row.upcomingSessions),
                .int(row.booked),
                .int(row.waitlist),
                .int(row.capacity),
                .int(row.occupancyPercent),
                .text(row.instructorPhone),
                .text(row.instructorEmail),
                .text(course.details)
            ])
        }

        var summaryRows: [[XlsxCell]] = [[
            .text(groupBy.label), .text("Corsi"), .text("Corsi attivi"),
            .text("Lezioni future"), .text("Prenotati"), .text("Lista d'attesa"),
            .text("Posti disponibili totali"), .text("Occupazione media (%)"),
            .text("Elenco corsi")
        ]]

        var grouped: [String: [CourseRow]] = [:]
        for row in sortedRows {
            grouped[groupName(row), default: []].append(row)
        }
        let groupNames = grouped.keys.sorted { lower($0) < lower($1) }
        for name in groupNames {
            let groupRows = grouped[name] ?? []
            let booked = groupRows.reduce(0) { $0 + $1.booked }
            let capacity = groupRows.reduce(0) { $0 + $1.capacity }
            let occupancy = capacity > 0
                ? Int((Double(booked) / Double(capacity) * 100.0).rounded())
                : 0
            let disciplines = Array(Set(groupRows.map { $0.discipline }))
                .sorted { lower($0) < lower($1) }
                .joined(separator: "; ")
            summaryRows.append([
                .text(name),
                .int(groupRows.count),
                .int(groupRows.filter { $0.course.isActive }.count),
                .int(groupRows.reduce(0) { $0 + $1.upcomingSessions }),
                .int(booked),
                .int(groupRows.reduce(0) { $0 + $1.waitlist }),
                .int(capacity),
                .int(occupancy),
                .text(disciplines)
            ])
        }

        return try XlsxWriter.write(sheets: [
            XlsxSheet(name: sheetCourses, rows: courseSheetRows),
            XlsxSheet(name: sheetSummary, rows: summaryRows)
        ])
    }
}

import Foundation
import SwiftData

struct BackupSettings: Codable {
    var businessName: String
    var operatorName: String
    var leadDays: Int
    var lowCreditThreshold: Int
    var blockDuplicateCheckIn: Bool
    var selectedLocationID: UUID?
}

struct BackupPayload: Codable {
    var version: Int
    var exportedAt: Date
    var locations: [LocationBackup]
    var rooms: [RoomBackup]
    var members: [MemberBackup]
    var plans: [PlanBackup]
    var memberships: [MembershipBackup]
    var checkIns: [CheckInBackup]
    var payments: [PaymentBackup]
    var courses: [CourseBackup]
    var sessions: [SessionBackup]
    var bookings: [BookingBackup]
    var instructors: [InstructorBackup]
    var staff: [StaffBackup]
    var audits: [AuditBackup]
    var settings: BackupSettings?
}

struct BackupPreview {
    let version: Int
    let exportedAt: Date?
    let locations: Int
    let rooms: Int
    let members: Int
    let plans: Int
    let memberships: Int
    let checkIns: Int
    let payments: Int
    let courses: Int
    let sessions: Int
    let bookings: Int
    let instructors: Int
    let staff: Int
    let audits: Int
    let hasSettings: Bool

    var totalRecords: Int {
        locations + rooms + members + plans + memberships + checkIns + payments +
            courses + sessions + bookings + instructors + staff + audits
    }

    var summaryText: String {
        var lines: [String] = []
        lines.append("La configurazione contiene:")
        lines.append("- \(locations) sedi, \(rooms) sale, \(instructors) istruttori, \(staff) operatori")
        lines.append("- \(members) iscritti, \(plans) piani, \(memberships) abbonamenti")
        lines.append("- \(checkIns) ingressi, \(payments) pagamenti, \(courses) corsi, \(sessions) lezioni")
        lines.append("- \(bookings) prenotazioni, \(audits) voci di registro")
        lines.append("")
        lines.append("Importandola verranno sostituiti tutti i dati presenti su questo dispositivo. PIN, blocco app, biometria e permesso notifiche non vengono trasferiti.")
        return lines.joined(separator: "\n")
    }
}

struct BackupImportResult {
    let settings: BackupSettings?
    let locationIDs: Set<UUID>
}

struct PendingConfigurationImport: Identifiable {
    let id = UUID()
    let data: Data
    let preview: BackupPreview
}

enum BackupError: LocalizedError {
    case unsupportedVersion(Int)
    case invalidVersion(Int)

    var errorDescription: String? {
        switch self {
        case .unsupportedVersion(let version):
            return "File creato da una versione più recente dell'app (versione \(version))."
        case .invalidVersion(let version):
            return "Versione della configurazione non supportata (\(version))."
        }
    }
}

struct LocationBackup: Codable {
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
}

struct RoomBackup: Codable {
    var id: UUID
    var name: String
    var capacity: Int
    var locationID: UUID?
}

struct MemberBackup: Codable {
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
}

struct PlanBackup: Codable {
    var id: UUID
    var name: String
    var type: PlanType
    var price: Double
    var credits: Int
    var durationDays: Int
    var validityDays: Int
    var graceDays: Int
    var maxFreezes: Int
    var allowedLocationIDs: [UUID]
    var colorHex: String
    var notes: String
    var isActive: Bool
    var createdAt: Date
}

struct MembershipBackup: Codable {
    var id: UUID
    var memberID: UUID?
    var planID: UUID?
    var startDate: Date
    var endDate: Date?
    var creditsRemaining: Int
    var pricePaid: Double
    var purchasedAtLocationID: UUID?
    var isSuspended: Bool
    var suspendedAt: Date?
    var freezeCount: Int
    var isCancelled: Bool
    var graceDays: Int
    var notes: String
    var createdAt: Date
}

struct CheckInBackup: Codable {
    var id: UUID
    var date: Date
    var kind: CheckInKind
    var memberID: UUID?
    var membershipID: UUID?
    var locationID: UUID?
    var amountPaid: Double
    var operatorName: String
    var note: String
    var courseSessionID: UUID?
}

struct PaymentBackup: Codable {
    var id: UUID
    var date: Date
    var amount: Double
    var method: PaymentMethod
    var memberID: UUID?
    var membershipID: UUID?
    var locationID: UUID?
    var receiptNumber: String
    var kind: String
    var note: String
}

struct CourseBackup: Codable {
    var id: UUID
    var name: String
    var details: String
    var colorHex: String
    var locationID: UUID?
    var roomID: UUID?
    var instructorID: UUID?
    var capacity: Int
    var durationMinutes: Int
    var weekday: Int
    var startHour: Int
    var startMinute: Int
    var isActive: Bool
    var createdAt: Date
}

struct SessionBackup: Codable {
    var id: UUID
    var startDate: Date
    var endDate: Date
    var courseID: UUID?
    var roomID: UUID?
    var instructorID: UUID?
    var capacityOverride: Int?
    var isCancelled: Bool
    var notes: String
}

struct BookingBackup: Codable {
    var id: UUID
    var createdAt: Date
    var status: BookingStatus
    var sessionID: UUID?
    var memberID: UUID?
    var note: String
}

struct InstructorBackup: Codable {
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
}

struct StaffBackup: Codable {
    var id: UUID
    var name: String
    var role: StaffRole
    var locationID: UUID?
    var isActive: Bool
    var createdAt: Date
}

struct AuditBackup: Codable {
    var id: UUID
    var date: Date
    var actor: String
    var action: String
    var details: String
}

enum BackupService {
    static let currentVersion = 2

    static func exportData(context: ModelContext, settings: BackupSettings? = nil) throws -> Data {
        let locations = try context.fetch(FetchDescriptor<Location>())
        let rooms = try context.fetch(FetchDescriptor<Room>())
        let members = try context.fetch(FetchDescriptor<Member>())
        let plans = try context.fetch(FetchDescriptor<MembershipPlan>())
        let memberships = try context.fetch(FetchDescriptor<Membership>())
        let checkIns = try context.fetch(FetchDescriptor<CheckIn>())
        let payments = try context.fetch(FetchDescriptor<Payment>())
        let courses = try context.fetch(FetchDescriptor<Course>())
        let sessions = try context.fetch(FetchDescriptor<CourseSession>())
        let bookings = try context.fetch(FetchDescriptor<Booking>())
        let instructors = try context.fetch(FetchDescriptor<Instructor>())
        let staff = try context.fetch(FetchDescriptor<StaffUser>())
        let audits = try context.fetch(FetchDescriptor<AuditLog>())

        let payload = BackupPayload(
            version: currentVersion,
            exportedAt: .now,
            locations: locations.map {
                LocationBackup(
                    id: $0.id, name: $0.name, address: $0.address, city: $0.city,
                    postalCode: $0.postalCode, phone: $0.phone, email: $0.email,
                    colorHex: $0.colorHex, openingHours: $0.openingHours,
                    singleEntryPrice: $0.singleEntryPrice, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            rooms: rooms.map {
                RoomBackup(id: $0.id, name: $0.name, capacity: $0.capacity, locationID: $0.location?.id)
            },
            members: members.map {
                MemberBackup(
                    id: $0.id, firstName: $0.firstName, lastName: $0.lastName,
                    phone: $0.phone, email: $0.email, birthDate: $0.birthDate,
                    taxCode: $0.taxCode, cardCode: $0.cardCode, photoData: $0.photoData,
                    isActive: $0.isActive, allowedLocationIDs: $0.allowedLocationIDs,
                    gdprConsent: $0.gdprConsent, marketingConsent: $0.marketingConsent,
                    notes: $0.notes, createdAt: $0.createdAt
                )
            },
            plans: plans.map {
                PlanBackup(
                    id: $0.id, name: $0.name, type: $0.type, price: $0.price,
                    credits: $0.credits, durationDays: $0.durationDays,
                    validityDays: $0.validityDays, graceDays: $0.graceDays,
                    maxFreezes: $0.maxFreezes, allowedLocationIDs: $0.allowedLocationIDs,
                    colorHex: $0.colorHex, notes: $0.notes, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            memberships: memberships.map {
                MembershipBackup(
                    id: $0.id, memberID: $0.member?.id, planID: $0.plan?.id,
                    startDate: $0.startDate, endDate: $0.endDate,
                    creditsRemaining: $0.creditsRemaining, pricePaid: $0.pricePaid,
                    purchasedAtLocationID: $0.purchasedAtLocationID,
                    isSuspended: $0.isSuspended, suspendedAt: $0.suspendedAt,
                    freezeCount: $0.freezeCount, isCancelled: $0.isCancelled,
                    graceDays: $0.graceDays, notes: $0.notes, createdAt: $0.createdAt
                )
            },
            checkIns: checkIns.map {
                CheckInBackup(
                    id: $0.id, date: $0.date, kind: $0.kind, memberID: $0.member?.id,
                    membershipID: $0.membership?.id, locationID: $0.locationID,
                    amountPaid: $0.amountPaid, operatorName: $0.operatorName,
                    note: $0.note, courseSessionID: $0.courseSessionID
                )
            },
            payments: payments.map {
                PaymentBackup(
                    id: $0.id, date: $0.date, amount: $0.amount, method: $0.method,
                    memberID: $0.member?.id, membershipID: $0.membership?.id,
                    locationID: $0.locationID, receiptNumber: $0.receiptNumber,
                    kind: $0.kind, note: $0.note
                )
            },
            courses: courses.map {
                CourseBackup(
                    id: $0.id, name: $0.name, details: $0.details, colorHex: $0.colorHex,
                    locationID: $0.location?.id, roomID: $0.room?.id,
                    instructorID: $0.instructor?.id, capacity: $0.capacity,
                    durationMinutes: $0.durationMinutes, weekday: $0.weekday,
                    startHour: $0.startHour, startMinute: $0.startMinute,
                    isActive: $0.isActive, createdAt: $0.createdAt
                )
            },
            sessions: sessions.map {
                SessionBackup(
                    id: $0.id, startDate: $0.startDate, endDate: $0.endDate,
                    courseID: $0.course?.id, roomID: $0.room?.id,
                    instructorID: $0.instructor?.id, capacityOverride: $0.capacityOverride,
                    isCancelled: $0.isCancelled, notes: $0.notes
                )
            },
            bookings: bookings.map {
                BookingBackup(
                    id: $0.id, createdAt: $0.createdAt, status: $0.status,
                    sessionID: $0.session?.id, memberID: $0.member?.id, note: $0.note
                )
            },
            instructors: instructors.map {
                InstructorBackup(
                    id: $0.id, firstName: $0.firstName, lastName: $0.lastName,
                    phone: $0.phone, email: $0.email, colorHex: $0.colorHex,
                    locationIDs: $0.locationIDs, isActive: $0.isActive,
                    notes: $0.notes, createdAt: $0.createdAt
                )
            },
            staff: staff.map {
                StaffBackup(
                    id: $0.id, name: $0.name, role: $0.role,
                    locationID: $0.locationID, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            audits: audits.map {
                AuditBackup(id: $0.id, date: $0.date, actor: $0.actor, action: $0.action, details: $0.details)
            },
            settings: settings
        )

        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(payload)
    }

    /// Legge e valida il file senza modificare il database, per mostrare il riepilogo prima di importare.
    static func preview(data: Data) throws -> BackupPreview {
        let payload = try decodePayload(data)
        let settings = normalizedSettings(for: payload)
        return BackupPreview(
            version: payload.version,
            exportedAt: payload.exportedAt,
            locations: payload.locations.count,
            rooms: payload.rooms.count,
            members: payload.members.count,
            plans: payload.plans.count,
            memberships: payload.memberships.count,
            checkIns: payload.checkIns.count,
            payments: payload.payments.count,
            courses: payload.courses.count,
            sessions: payload.sessions.count,
            bookings: payload.bookings.count,
            instructors: payload.instructors.count,
            staff: payload.staff.count,
            audits: payload.audits.count,
            hasSettings: settings != nil
        )
    }

    /// Importa una configurazione completa. Il file viene decodificato e validato prima di
    /// toccare i dati; le cancellazioni e le nuove scritture vengono salvate insieme e, in
    /// caso di errore, il contesto viene ripristinato con rollback.
    @discardableResult
    static func importData(_ data: Data, context: ModelContext) throws -> BackupImportResult {
        let payload = try decodePayload(data)
        let settings = normalizedSettings(for: payload)

        try deleteAllRecords(context: context)

        var locations: [UUID: Location] = [:]
        var rooms: [UUID: Room] = [:]
        var members: [UUID: Member] = [:]
        var plans: [UUID: MembershipPlan] = [:]
        var memberships: [UUID: Membership] = [:]
        var courses: [UUID: Course] = [:]
        var sessions: [UUID: CourseSession] = [:]
        var instructors: [UUID: Instructor] = [:]

        for dto in payload.locations {
            let location = Location(
                id: dto.id, name: dto.name, address: dto.address, city: dto.city,
                postalCode: dto.postalCode, phone: dto.phone, email: dto.email,
                colorHex: dto.colorHex, openingHours: dto.openingHours,
                singleEntryPrice: dto.singleEntryPrice, isActive: dto.isActive,
                createdAt: dto.createdAt
            )
            context.insert(location)
            locations[dto.id] = location
        }

        for dto in payload.instructors {
            let instructor = Instructor(
                id: dto.id, firstName: dto.firstName, lastName: dto.lastName,
                phone: dto.phone, email: dto.email, colorHex: dto.colorHex,
                locationIDs: dto.locationIDs, isActive: dto.isActive,
                notes: dto.notes, createdAt: dto.createdAt
            )
            context.insert(instructor)
            instructors[dto.id] = instructor
        }

        for dto in payload.rooms {
            let room = Room(
                id: dto.id,
                name: dto.name,
                capacity: dto.capacity,
                location: dto.locationID.flatMap { locations[$0] }
            )
            context.insert(room)
            rooms[dto.id] = room
        }

        for dto in payload.plans {
            let plan = MembershipPlan(
                id: dto.id, name: dto.name, type: dto.type, price: dto.price,
                credits: dto.credits, durationDays: dto.durationDays,
                validityDays: dto.validityDays, graceDays: dto.graceDays,
                maxFreezes: dto.maxFreezes, allowedLocationIDs: dto.allowedLocationIDs,
                colorHex: dto.colorHex, notes: dto.notes, isActive: dto.isActive,
                createdAt: dto.createdAt
            )
            context.insert(plan)
            plans[dto.id] = plan
        }

        for dto in payload.members {
            let member = Member(
                id: dto.id, firstName: dto.firstName, lastName: dto.lastName,
                phone: dto.phone, email: dto.email, birthDate: dto.birthDate,
                taxCode: dto.taxCode, cardCode: dto.cardCode, photoData: dto.photoData,
                isActive: dto.isActive, allowedLocationIDs: dto.allowedLocationIDs,
                gdprConsent: dto.gdprConsent, marketingConsent: dto.marketingConsent,
                notes: dto.notes, createdAt: dto.createdAt
            )
            context.insert(member)
            members[dto.id] = member
        }

        for dto in payload.memberships {
            let membership = Membership(
                id: dto.id,
                member: dto.memberID.flatMap { members[$0] },
                plan: dto.planID.flatMap { plans[$0] },
                startDate: dto.startDate, endDate: dto.endDate,
                creditsRemaining: dto.creditsRemaining, pricePaid: dto.pricePaid,
                purchasedAtLocationID: dto.purchasedAtLocationID,
                isSuspended: dto.isSuspended, suspendedAt: dto.suspendedAt,
                freezeCount: dto.freezeCount, isCancelled: dto.isCancelled,
                graceDays: dto.graceDays, notes: dto.notes, createdAt: dto.createdAt
            )
            context.insert(membership)
            memberships[dto.id] = membership
        }

        for dto in payload.courses {
            let course = Course(
                id: dto.id, name: dto.name, details: dto.details, colorHex: dto.colorHex,
                location: dto.locationID.flatMap { locations[$0] },
                room: dto.roomID.flatMap { rooms[$0] },
                instructor: dto.instructorID.flatMap { instructors[$0] },
                capacity: dto.capacity, durationMinutes: dto.durationMinutes,
                weekday: dto.weekday, startHour: dto.startHour,
                startMinute: dto.startMinute, isActive: dto.isActive,
                createdAt: dto.createdAt
            )
            context.insert(course)
            courses[dto.id] = course
        }

        for dto in payload.sessions {
            let session = CourseSession(
                id: dto.id, startDate: dto.startDate, endDate: dto.endDate,
                course: dto.courseID.flatMap { courses[$0] },
                room: dto.roomID.flatMap { rooms[$0] },
                instructor: dto.instructorID.flatMap { instructors[$0] },
                capacityOverride: dto.capacityOverride,
                isCancelled: dto.isCancelled, notes: dto.notes
            )
            context.insert(session)
            sessions[dto.id] = session
        }

        for dto in payload.bookings {
            let booking = Booking(
                id: dto.id, createdAt: dto.createdAt, status: dto.status,
                session: dto.sessionID.flatMap { sessions[$0] },
                member: dto.memberID.flatMap { members[$0] },
                note: dto.note
            )
            context.insert(booking)
        }

        for dto in payload.checkIns {
            let checkIn = CheckIn(
                id: dto.id, date: dto.date, kind: dto.kind,
                member: dto.memberID.flatMap { members[$0] },
                membership: dto.membershipID.flatMap { memberships[$0] },
                locationID: dto.locationID, amountPaid: dto.amountPaid,
                operatorName: dto.operatorName, note: dto.note,
                courseSessionID: dto.courseSessionID
            )
            context.insert(checkIn)
        }

        for dto in payload.payments {
            let payment = Payment(
                id: dto.id, date: dto.date, amount: dto.amount, method: dto.method,
                member: dto.memberID.flatMap { members[$0] },
                membership: dto.membershipID.flatMap { memberships[$0] },
                locationID: dto.locationID, receiptNumber: dto.receiptNumber,
                kind: dto.kind, note: dto.note
            )
            context.insert(payment)
        }

        for dto in payload.staff {
            let user = StaffUser(
                id: dto.id, name: dto.name, role: dto.role,
                locationID: dto.locationID, isActive: dto.isActive,
                createdAt: dto.createdAt
            )
            context.insert(user)
        }

        for dto in payload.audits {
            let audit = AuditLog(
                id: dto.id, date: dto.date, actor: dto.actor,
                action: dto.action, details: dto.details
            )
            context.insert(audit)
        }

        do {
            try context.save()
        } catch {
            context.rollback()
            throw error
        }
        return BackupImportResult(
            settings: settings,
            locationIDs: Set(payload.locations.map { $0.id })
        )
    }

    static func clearAll(context: ModelContext) throws {
        try deleteAllRecords(context: context)
        try context.save()
    }

    private static func decodePayload(_ data: Data) throws -> BackupPayload {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let payload = try decoder.decode(BackupPayload.self, from: data)
        guard payload.version >= 1 else {
            throw BackupError.invalidVersion(payload.version)
        }
        guard payload.version <= currentVersion else {
            throw BackupError.unsupportedVersion(payload.version)
        }
        return payload
    }

    private static func normalizedSettings(for payload: BackupPayload) -> BackupSettings? {
        guard let raw = payload.settings else { return nil }
        let locationIDs = Set(payload.locations.map { $0.id })
        let operatorName = raw.operatorName.trimmed
        return BackupSettings(
            businessName: raw.businessName,
            operatorName: operatorName.isEmpty ? "Titolare" : operatorName,
            leadDays: min(max(raw.leadDays, 1), 30),
            lowCreditThreshold: min(max(raw.lowCreditThreshold, 0), 10),
            blockDuplicateCheckIn: raw.blockDuplicateCheckIn,
            selectedLocationID: raw.selectedLocationID.flatMap { locationIDs.contains($0) ? $0 : nil }
        )
    }

    private static func deleteAllRecords(context: ModelContext) throws {
        // La cancellazione batch (`delete(model:)`) di Core Data non gestisce le
        // relazioni con inverso obbligatorio (es. CheckIn.member) e fallisce con
        // "Constraint trigger violation". Eliminiamo quindi i record uno alla
        // volta, partendo dai figli verso i genitori, così le regole di cascata
        // vengono applicate correttamente.
        try deleteAll(Booking.self, context: context)
        try deleteAll(CheckIn.self, context: context)
        try deleteAll(Payment.self, context: context)
        try deleteAll(CourseSession.self, context: context)
        try deleteAll(Course.self, context: context)
        try deleteAll(Membership.self, context: context)
        try deleteAll(MembershipPlan.self, context: context)
        try deleteAll(Member.self, context: context)
        try deleteAll(Room.self, context: context)
        try deleteAll(Location.self, context: context)
        try deleteAll(Instructor.self, context: context)
        try deleteAll(StaffUser.self, context: context)
        try deleteAll(AuditLog.self, context: context)
    }

    private static func deleteAll<T: PersistentModel>(_ type: T.Type, context: ModelContext) throws {
        let items = try context.fetch(FetchDescriptor<T>())
        for item in items {
            context.delete(item)
        }
    }
}

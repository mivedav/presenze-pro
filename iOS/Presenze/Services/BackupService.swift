import Foundation
import SwiftData

struct BackupSettings: Codable {
    var businessName: String
    var operatorName: String
    var leadDays: Int
    var lowCreditThreshold: Int
    var blockDuplicateCheckIn: Bool
    var selectedLocationID: UUID?

    enum CodingKeys: String, CodingKey {
        case businessName, operatorName, leadDays, lowCreditThreshold, blockDuplicateCheckIn, selectedLocationID
    }

    init(
        businessName: String,
        operatorName: String,
        leadDays: Int,
        lowCreditThreshold: Int,
        blockDuplicateCheckIn: Bool,
        selectedLocationID: UUID?
    ) {
        self.businessName = businessName
        self.operatorName = operatorName
        self.leadDays = leadDays
        self.lowCreditThreshold = lowCreditThreshold
        self.blockDuplicateCheckIn = blockDuplicateCheckIn
        self.selectedLocationID = selectedLocationID
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        businessName = try container.decodeIfPresent(String.self, forKey: .businessName) ?? ""
        operatorName = try container.decodeIfPresent(String.self, forKey: .operatorName) ?? ""
        leadDays = try container.decodeIfPresent(Int.self, forKey: .leadDays) ?? 7
        lowCreditThreshold = try container.decodeIfPresent(Int.self, forKey: .lowCreditThreshold) ?? 2
        blockDuplicateCheckIn = try container.decodeIfPresent(Bool.self, forKey: .blockDuplicateCheckIn) ?? true
        selectedLocationID = try container.decodeIfPresent(UUID.self, forKey: .selectedLocationID)
    }
}

/// Sezioni selezionabili per export/import parziale (JSON v3).
enum BackupSection: String, CaseIterable, Hashable {
    case settings
    case locations
    case rooms
    case instructors
    case staff
    case plans
    case members
    case memberships
    case checkIns
    case payments
    case courses
    case sessions
    case bookings
    case audits

    var key: String { rawValue }

    var label: String {
        switch self {
        case .settings: return "Impostazioni attività"
        case .locations: return "Sedi"
        case .rooms: return "Sale"
        case .instructors: return "Istruttori"
        case .staff: return "Staff"
        case .plans: return "Piani di abbonamento"
        case .members: return "Iscritti"
        case .memberships: return "Abbonamenti"
        case .checkIns: return "Ingressi"
        case .payments: return "Pagamenti"
        case .courses: return "Corsi"
        case .sessions: return "Lezioni"
        case .bookings: return "Prenotazioni"
        case .audits: return "Registro attività"
        }
    }

    static var all: Set<BackupSection> { Set(BackupSection.allCases) }

    static var basic: Set<BackupSection> {
        [.settings, .locations, .rooms, .instructors, .staff, .plans]
    }

    static var membersAndMemberships: Set<BackupSection> {
        [.plans, .members, .memberships]
    }
}

struct BackupPayload: Codable {
    var version: Int
    var exportedAt: Date
    var includedSections: [String]?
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

    enum CodingKeys: String, CodingKey {
        case version, exportedAt, includedSections
        case locations, rooms, members, plans, memberships, checkIns, payments
        case courses, sessions, bookings, instructors, staff, audits, settings
    }

    init(
        version: Int,
        exportedAt: Date,
        includedSections: [String]?,
        locations: [LocationBackup] = [],
        rooms: [RoomBackup] = [],
        members: [MemberBackup] = [],
        plans: [PlanBackup] = [],
        memberships: [MembershipBackup] = [],
        checkIns: [CheckInBackup] = [],
        payments: [PaymentBackup] = [],
        courses: [CourseBackup] = [],
        sessions: [SessionBackup] = [],
        bookings: [BookingBackup] = [],
        instructors: [InstructorBackup] = [],
        staff: [StaffBackup] = [],
        audits: [AuditBackup] = [],
        settings: BackupSettings? = nil
    ) {
        self.version = version
        self.exportedAt = exportedAt
        self.includedSections = includedSections
        self.locations = locations
        self.rooms = rooms
        self.members = members
        self.plans = plans
        self.memberships = memberships
        self.checkIns = checkIns
        self.payments = payments
        self.courses = courses
        self.sessions = sessions
        self.bookings = bookings
        self.instructors = instructors
        self.staff = staff
        self.audits = audits
        self.settings = settings
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        version = try container.decodeIfPresent(Int.self, forKey: .version) ?? 1
        exportedAt = try container.decodeIfPresent(Date.self, forKey: .exportedAt) ?? .distantPast
        includedSections = try container.decodeIfPresent([String].self, forKey: .includedSections)
        locations = try container.decodeIfPresent([LocationBackup].self, forKey: .locations) ?? []
        rooms = try container.decodeIfPresent([RoomBackup].self, forKey: .rooms) ?? []
        members = try container.decodeIfPresent([MemberBackup].self, forKey: .members) ?? []
        plans = try container.decodeIfPresent([PlanBackup].self, forKey: .plans) ?? []
        memberships = try container.decodeIfPresent([MembershipBackup].self, forKey: .memberships) ?? []
        checkIns = try container.decodeIfPresent([CheckInBackup].self, forKey: .checkIns) ?? []
        payments = try container.decodeIfPresent([PaymentBackup].self, forKey: .payments) ?? []
        courses = try container.decodeIfPresent([CourseBackup].self, forKey: .courses) ?? []
        sessions = try container.decodeIfPresent([SessionBackup].self, forKey: .sessions) ?? []
        bookings = try container.decodeIfPresent([BookingBackup].self, forKey: .bookings) ?? []
        instructors = try container.decodeIfPresent([InstructorBackup].self, forKey: .instructors) ?? []
        staff = try container.decodeIfPresent([StaffBackup].self, forKey: .staff) ?? []
        audits = try container.decodeIfPresent([AuditBackup].self, forKey: .audits) ?? []
        settings = try container.decodeIfPresent(BackupSettings.self, forKey: .settings)
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encode(version, forKey: .version)
        try container.encode(exportedAt, forKey: .exportedAt)
        try container.encodeIfPresent(includedSections, forKey: .includedSections)
        let included = Set(includedSections ?? BackupSection.allCases.map { $0.rawValue })
        if included.contains(BackupSection.locations.key) { try container.encode(locations, forKey: .locations) }
        if included.contains(BackupSection.rooms.key) { try container.encode(rooms, forKey: .rooms) }
        if included.contains(BackupSection.members.key) { try container.encode(members, forKey: .members) }
        if included.contains(BackupSection.plans.key) { try container.encode(plans, forKey: .plans) }
        if included.contains(BackupSection.memberships.key) { try container.encode(memberships, forKey: .memberships) }
        if included.contains(BackupSection.checkIns.key) { try container.encode(checkIns, forKey: .checkIns) }
        if included.contains(BackupSection.payments.key) { try container.encode(payments, forKey: .payments) }
        if included.contains(BackupSection.courses.key) { try container.encode(courses, forKey: .courses) }
        if included.contains(BackupSection.sessions.key) { try container.encode(sessions, forKey: .sessions) }
        if included.contains(BackupSection.bookings.key) { try container.encode(bookings, forKey: .bookings) }
        if included.contains(BackupSection.instructors.key) { try container.encode(instructors, forKey: .instructors) }
        if included.contains(BackupSection.staff.key) { try container.encode(staff, forKey: .staff) }
        if included.contains(BackupSection.audits.key) { try container.encode(audits, forKey: .audits) }
        if included.contains(BackupSection.settings.key) {
            try container.encodeIfPresent(settings, forKey: .settings)
        }
    }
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
    let sections: Set<BackupSection>

    var totalRecords: Int {
        locations + rooms + members + plans + memberships + checkIns + payments +
            courses + sessions + bookings + instructors + staff + audits
    }

    var isPartial: Bool {
        sections != BackupSection.all
    }

    func selectedSectionsText() -> String {
        BackupSection.allCases.filter { sections.contains($0) }.map { $0.label }.joined(separator: ", ")
    }

    var summaryText: String {
        var lines: [String] = []
        lines.append(isPartial ? "La configurazione parziale contiene:" : "La configurazione contiene:")
        if sections.contains(.locations) || sections.contains(.rooms) {
            lines.append("- \(locations) sedi, \(rooms) sale")
        }
        if sections.contains(.instructors) || sections.contains(.staff) {
            lines.append("- \(instructors) istruttori, \(staff) operatori")
        }
        if sections.contains(.members) || sections.contains(.plans) || sections.contains(.memberships) {
            lines.append("- \(members) iscritti, \(plans) piani, \(memberships) abbonamenti")
        }
        if sections.contains(.checkIns) || sections.contains(.payments) ||
            sections.contains(.courses) || sections.contains(.sessions) {
            lines.append("- \(checkIns) ingressi, \(payments) pagamenti, \(courses) corsi, \(sessions) lezioni")
        }
        if sections.contains(.bookings) || sections.contains(.audits) {
            lines.append("- \(bookings) prenotazioni, \(audits) voci di registro")
        }
        if sections.contains(.settings) {
            lines.append("- preferenze attività")
        }
        lines.append("")
        lines.append("Sezioni incluse: \(selectedSectionsText()).")
        if isPartial {
            lines.append("Importando verranno sostituite solo le sezioni incluse; tutte le altre sezioni del dispositivo restano invariate. PIN, blocco app, biometria e permesso notifiche non vengono trasferiti.")
        } else {
            lines.append("Importandola verranno sostituiti tutti i dati presenti su questo dispositivo. PIN, blocco app, biometria e permesso notifiche non vengono trasferiti.")
        }
        return lines.joined(separator: "\n")
    }
}

struct BackupImportResult {
    let settings: BackupSettings?
    let locationIDs: Set<UUID>
    let sections: Set<BackupSection>

    init(settings: BackupSettings?, locationIDs: Set<UUID>, sections: Set<BackupSection> = BackupSection.all) {
        self.settings = settings
        self.locationIDs = locationIDs
        self.sections = sections
    }
}

struct PendingConfigurationImport: Identifiable {
    let id = UUID()
    let data: Data
    let preview: BackupPreview
}

enum BackupError: LocalizedError {
    case unsupportedVersion(Int)
    case invalidVersion(Int)
    case missingSections
    case unknownSection(String)
    case emptySections
    case referenceProblems([String])

    var errorDescription: String? {
        switch self {
        case .unsupportedVersion(let version):
            return "File creato da una versione più recente dell'app (versione \(version))."
        case .invalidVersion(let version):
            return "Versione della configurazione non supportata (\(version))."
        case .missingSections:
            return "File di configurazione incompleto: manca l'elenco delle sezioni incluse."
        case .unknownSection(let key):
            return "Sezione di configurazione sconosciuta: \(key)"
        case .emptySections:
            return "Il file non contiene sezioni da importare."
        case .referenceProblems(let problems):
            let shown = problems.prefix(6).joined(separator: "; ")
            let missing = problems.count - min(problems.count, 6)
            let more = missing > 0 ? " e altri \(missing) riferimenti mancanti" : ""
            return "Impossibile importare: riferimenti mancanti o sezioni collegate non incluse (\(shown)\(more)). Includi anche i dati collegati oppure importa su un dispositivo che li contiene già."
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

private struct BackupSnapshot {
    var locations: [LocationBackup] = []
    var rooms: [RoomBackup] = []
    var members: [MemberBackup] = []
    var plans: [PlanBackup] = []
    var memberships: [MembershipBackup] = []
    var checkIns: [CheckInBackup] = []
    var payments: [PaymentBackup] = []
    var courses: [CourseBackup] = []
    var sessions: [SessionBackup] = []
    var bookings: [BookingBackup] = []
    var instructors: [InstructorBackup] = []
    var staff: [StaffBackup] = []
    var audits: [AuditBackup] = []
}

enum BackupService {
    static let currentVersion = 3

    // MARK: - Export

    static func exportData(
        context: ModelContext,
        settings: BackupSettings? = nil,
        sections: Set<BackupSection> = BackupSection.all
    ) throws -> Data {
        let selected = Set(BackupSection.allCases.filter { sections.contains($0) })
        guard !selected.isEmpty else {
            throw BackupError.emptySections
        }
        let snapshot = try snapshot(context)

        let payload = BackupPayload(
            version: currentVersion,
            exportedAt: .now,
            includedSections: BackupSection.allCases.filter { selected.contains($0) }.map { $0.key },
            locations: selected.contains(.locations) ? snapshot.locations : [],
            rooms: selected.contains(.rooms) ? snapshot.rooms : [],
            members: selected.contains(.members) ? snapshot.members : [],
            plans: selected.contains(.plans) ? snapshot.plans : [],
            memberships: selected.contains(.memberships) ? snapshot.memberships : [],
            checkIns: selected.contains(.checkIns) ? snapshot.checkIns : [],
            payments: selected.contains(.payments) ? snapshot.payments : [],
            courses: selected.contains(.courses) ? snapshot.courses : [],
            sessions: selected.contains(.sessions) ? snapshot.sessions : [],
            bookings: selected.contains(.bookings) ? snapshot.bookings : [],
            instructors: selected.contains(.instructors) ? snapshot.instructors : [],
            staff: selected.contains(.staff) ? snapshot.staff : [],
            audits: selected.contains(.audits) ? snapshot.audits : [],
            settings: selected.contains(.settings) ? settings : nil
        )

        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(payload)
    }

    // MARK: - Preview

    /// Legge e valida il file senza modificare il database, per mostrare il riepilogo prima di importare.
    static func preview(data: Data) throws -> BackupPreview {
        let parsed = try parse(data)
        let payload = parsed.payload
        let sections = parsed.sections
        func count(_ condition: BackupSection, _ value: Int) -> Int {
            sections.contains(condition) ? value : 0
        }
        return BackupPreview(
            version: payload.version,
            exportedAt: payload.exportedAt,
            locations: count(.locations, payload.locations.count),
            rooms: count(.rooms, payload.rooms.count),
            members: count(.members, payload.members.count),
            plans: count(.plans, payload.plans.count),
            memberships: count(.memberships, payload.memberships.count),
            checkIns: count(.checkIns, payload.checkIns.count),
            payments: count(.payments, payload.payments.count),
            courses: count(.courses, payload.courses.count),
            sessions: count(.sessions, payload.sessions.count),
            bookings: count(.bookings, payload.bookings.count),
            instructors: count(.instructors, payload.instructors.count),
            staff: count(.staff, payload.staff.count),
            audits: count(.audits, payload.audits.count),
            hasSettings: sections.contains(.settings) && payload.settings != nil,
            sections: sections
        )
    }

    // MARK: - Import

    /// Importa una configurazione completa o parziale. Il file viene decodificato e validato
    /// prima di toccare i dati; per i file parziali vengono sostituite solo le sezioni incluse,
    /// mentre tutte le altre restano invariate. Le modifiche vengono salvate insieme e, in caso
    /// di errore, il contesto viene ripristinato con rollback.
    @discardableResult
    static func importData(_ data: Data, context: ModelContext) throws -> BackupImportResult {
        let parsed = try parse(data)
        let payload = parsed.payload
        let sections = parsed.sections

        let existingLocations = try context.fetch(FetchDescriptor<Location>())
        let existingRooms = try context.fetch(FetchDescriptor<Room>())
        let existingMembers = try context.fetch(FetchDescriptor<Member>())
        let existingPlans = try context.fetch(FetchDescriptor<MembershipPlan>())
        let existingMemberships = try context.fetch(FetchDescriptor<Membership>())
        let existingCheckIns = try context.fetch(FetchDescriptor<CheckIn>())
        let existingPayments = try context.fetch(FetchDescriptor<Payment>())
        let existingCourses = try context.fetch(FetchDescriptor<Course>())
        let existingSessions = try context.fetch(FetchDescriptor<CourseSession>())
        let existingBookings = try context.fetch(FetchDescriptor<Booking>())
        let existingInstructors = try context.fetch(FetchDescriptor<Instructor>())
        let existingStaff = try context.fetch(FetchDescriptor<StaffUser>())
        let existingAudits = try context.fetch(FetchDescriptor<AuditLog>())

        let current = BackupSnapshot(
            locations: existingLocations.map {
                LocationBackup(
                    id: $0.id, name: $0.name, address: $0.address, city: $0.city,
                    postalCode: $0.postalCode, phone: $0.phone, email: $0.email,
                    colorHex: $0.colorHex, openingHours: $0.openingHours,
                    singleEntryPrice: $0.singleEntryPrice, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            rooms: existingRooms.map {
                RoomBackup(id: $0.id, name: $0.name, capacity: $0.capacity, locationID: $0.location?.id)
            },
            members: existingMembers.map {
                MemberBackup(
                    id: $0.id, firstName: $0.firstName, lastName: $0.lastName,
                    phone: $0.phone, email: $0.email, birthDate: $0.birthDate,
                    taxCode: $0.taxCode, cardCode: $0.cardCode, photoData: $0.photoData,
                    isActive: $0.isActive, allowedLocationIDs: $0.allowedLocationIDs,
                    gdprConsent: $0.gdprConsent, marketingConsent: $0.marketingConsent,
                    notes: $0.notes, createdAt: $0.createdAt
                )
            },
            plans: existingPlans.map {
                PlanBackup(
                    id: $0.id, name: $0.name, type: $0.type, price: $0.price,
                    credits: $0.credits, durationDays: $0.durationDays,
                    validityDays: $0.validityDays, graceDays: $0.graceDays,
                    maxFreezes: $0.maxFreezes, allowedLocationIDs: $0.allowedLocationIDs,
                    colorHex: $0.colorHex, notes: $0.notes, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            memberships: existingMemberships.map {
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
            checkIns: existingCheckIns.map {
                CheckInBackup(
                    id: $0.id, date: $0.date, kind: $0.kind, memberID: $0.member?.id,
                    membershipID: $0.membership?.id, locationID: $0.locationID,
                    amountPaid: $0.amountPaid, operatorName: $0.operatorName,
                    note: $0.note, courseSessionID: $0.courseSessionID
                )
            },
            payments: existingPayments.map {
                PaymentBackup(
                    id: $0.id, date: $0.date, amount: $0.amount, method: $0.method,
                    memberID: $0.member?.id, membershipID: $0.membership?.id,
                    locationID: $0.locationID, receiptNumber: $0.receiptNumber,
                    kind: $0.kind, note: $0.note
                )
            },
            courses: existingCourses.map {
                CourseBackup(
                    id: $0.id, name: $0.name, details: $0.details, colorHex: $0.colorHex,
                    locationID: $0.location?.id, roomID: $0.room?.id,
                    instructorID: $0.instructor?.id, capacity: $0.capacity,
                    durationMinutes: $0.durationMinutes, weekday: $0.weekday,
                    startHour: $0.startHour, startMinute: $0.startMinute,
                    isActive: $0.isActive, createdAt: $0.createdAt
                )
            },
            sessions: existingSessions.map {
                SessionBackup(
                    id: $0.id, startDate: $0.startDate, endDate: $0.endDate,
                    courseID: $0.course?.id, roomID: $0.room?.id,
                    instructorID: $0.instructor?.id, capacityOverride: $0.capacityOverride,
                    isCancelled: $0.isCancelled, notes: $0.notes
                )
            },
            bookings: existingBookings.map {
                BookingBackup(
                    id: $0.id, createdAt: $0.createdAt, status: $0.status,
                    sessionID: $0.session?.id, memberID: $0.member?.id, note: $0.note
                )
            },
            instructors: existingInstructors.map {
                InstructorBackup(
                    id: $0.id, firstName: $0.firstName, lastName: $0.lastName,
                    phone: $0.phone, email: $0.email, colorHex: $0.colorHex,
                    locationIDs: $0.locationIDs, isActive: $0.isActive,
                    notes: $0.notes, createdAt: $0.createdAt
                )
            },
            staff: existingStaff.map {
                StaffBackup(
                    id: $0.id, name: $0.name, role: $0.role,
                    locationID: $0.locationID, isActive: $0.isActive,
                    createdAt: $0.createdAt
                )
            },
            audits: existingAudits.map {
                AuditBackup(id: $0.id, date: $0.date, actor: $0.actor, action: $0.action, details: $0.details)
            }
        )

        let effectiveLocations = sections.contains(.locations) ? payload.locations : current.locations
        let effectiveRooms = sections.contains(.rooms) ? payload.rooms : current.rooms
        let effectiveMembers = sections.contains(.members) ? payload.members : current.members
        let effectivePlans = sections.contains(.plans) ? payload.plans : current.plans
        let effectiveMemberships = sections.contains(.memberships) ? payload.memberships : current.memberships
        let effectiveCheckIns = sections.contains(.checkIns) ? payload.checkIns : current.checkIns
        let effectivePayments = sections.contains(.payments) ? payload.payments : current.payments
        let effectiveCourses = sections.contains(.courses) ? payload.courses : current.courses
        let effectiveSessions = sections.contains(.sessions) ? payload.sessions : current.sessions
        let effectiveBookings = sections.contains(.bookings) ? payload.bookings : current.bookings
        let effectiveInstructors = sections.contains(.instructors) ? payload.instructors : current.instructors
        let effectiveStaff = sections.contains(.staff) ? payload.staff : current.staff

        let effectiveSettings = normalizedSettings(
            for: payload,
            sections: sections,
            locationIDs: Set(effectiveLocations.map { $0.id })
        )

        try validateReferences(
            locations: effectiveLocations,
            rooms: effectiveRooms,
            members: effectiveMembers,
            plans: effectivePlans,
            memberships: effectiveMemberships,
            checkIns: effectiveCheckIns,
            payments: effectivePayments,
            courses: effectiveCourses,
            sessions: effectiveSessions,
            bookings: effectiveBookings,
            instructors: effectiveInstructors,
            staff: effectiveStaff
        )

        do {
            // 1. Aggiorna/inserisce le entità delle sezioni incluse mantenendo gli oggetti
            //    esistenti con lo stesso ID, così i riferimenti delle sezioni non incluse restano validi.
            let locationsMap: [UUID: Location]
            if sections.contains(.locations) {
                locationsMap = reconcileLocations(payload.locations, existing: existingLocations, context: context)
            } else {
                locationsMap = dictionary(existingLocations, key: { $0.id })
            }

            let instructorsMap: [UUID: Instructor]
            if sections.contains(.instructors) {
                instructorsMap = reconcileInstructors(payload.instructors, existing: existingInstructors, context: context)
            } else {
                instructorsMap = dictionary(existingInstructors, key: { $0.id })
            }

            let roomsMap: [UUID: Room]
            if sections.contains(.rooms) {
                roomsMap = reconcileRooms(payload.rooms, existing: existingRooms, locations: locationsMap, context: context)
            } else {
                roomsMap = dictionary(existingRooms, key: { $0.id })
            }

            let plansMap: [UUID: MembershipPlan]
            if sections.contains(.plans) {
                plansMap = reconcilePlans(payload.plans, existing: existingPlans, context: context)
            } else {
                plansMap = dictionary(existingPlans, key: { $0.id })
            }

            let membersMap: [UUID: Member]
            if sections.contains(.members) {
                membersMap = reconcileMembers(payload.members, existing: existingMembers, context: context)
            } else {
                membersMap = dictionary(existingMembers, key: { $0.id })
            }

            let membershipsMap: [UUID: Membership]
            if sections.contains(.memberships) {
                membershipsMap = reconcileMemberships(
                    payload.memberships, existing: existingMemberships,
                    members: membersMap, plans: plansMap, context: context
                )
            } else {
                membershipsMap = dictionary(existingMemberships, key: { $0.id })
            }

            let coursesMap: [UUID: Course]
            if sections.contains(.courses) {
                coursesMap = reconcileCourses(
                    payload.courses, existing: existingCourses,
                    locations: locationsMap, rooms: roomsMap, instructors: instructorsMap,
                    context: context
                )
            } else {
                coursesMap = dictionary(existingCourses, key: { $0.id })
            }

            let sessionsMap: [UUID: CourseSession]
            if sections.contains(.sessions) {
                sessionsMap = reconcileSessions(
                    payload.sessions, existing: existingSessions,
                    courses: coursesMap, rooms: roomsMap, instructors: instructorsMap,
                    context: context
                )
            } else {
                sessionsMap = dictionary(existingSessions, key: { $0.id })
            }

            if sections.contains(.bookings) {
                _ = reconcileBookings(
                    payload.bookings, existing: existingBookings,
                    sessions: sessionsMap, members: membersMap, context: context
                )
            }
            if sections.contains(.checkIns) {
                _ = reconcileCheckIns(
                    payload.checkIns, existing: existingCheckIns,
                    members: membersMap, memberships: membershipsMap, context: context
                )
            }
            if sections.contains(.payments) {
                _ = reconcilePayments(
                    payload.payments, existing: existingPayments,
                    members: membersMap, memberships: membershipsMap, context: context
                )
            }
            if sections.contains(.staff) {
                _ = reconcileStaff(payload.staff, existing: existingStaff, context: context)
            }
            if sections.contains(.audits) {
                _ = reconcileAudits(payload.audits, existing: existingAudits, context: context)
            }

            // 2. Elimina i record rimossi nelle sezioni incluse, dai figli verso i genitori.
            if sections.contains(.bookings) {
                deleteRemoved(existingBookings, keeping: Set(payload.bookings.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.checkIns) {
                deleteRemoved(existingCheckIns, keeping: Set(payload.checkIns.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.payments) {
                deleteRemoved(existingPayments, keeping: Set(payload.payments.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.sessions) {
                deleteRemoved(existingSessions, keeping: Set(payload.sessions.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.courses) {
                deleteRemoved(existingCourses, keeping: Set(payload.courses.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.memberships) {
                deleteRemoved(existingMemberships, keeping: Set(payload.memberships.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.plans) {
                deleteRemoved(existingPlans, keeping: Set(payload.plans.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.members) {
                deleteRemoved(existingMembers, keeping: Set(payload.members.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.rooms) {
                deleteRemoved(existingRooms, keeping: Set(payload.rooms.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.locations) {
                deleteRemoved(existingLocations, keeping: Set(payload.locations.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.instructors) {
                deleteRemoved(existingInstructors, keeping: Set(payload.instructors.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.staff) {
                deleteRemoved(existingStaff, keeping: Set(payload.staff.map { $0.id }), id: { $0.id }, context: context)
            }
            if sections.contains(.audits) {
                deleteRemoved(existingAudits, keeping: Set(payload.audits.map { $0.id }), id: { $0.id }, context: context)
            }

            try context.save()
        } catch {
            context.rollback()
            throw error
        }

        return BackupImportResult(
            settings: effectiveSettings,
            locationIDs: Set(effectiveLocations.map { $0.id }),
            sections: sections
        )
    }

    static func clearAll(context: ModelContext) throws {
        try deleteAllRecords(context: context)
        try context.save()
    }

    // MARK: - Parsing / validation

    private static func parse(_ data: Data) throws -> (payload: BackupPayload, sections: Set<BackupSection>) {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let payload = try decoder.decode(BackupPayload.self, from: data)
        guard payload.version >= 1 else {
            throw BackupError.invalidVersion(payload.version)
        }
        guard payload.version <= currentVersion else {
            throw BackupError.unsupportedVersion(payload.version)
        }
        let sections: Set<BackupSection>
        if payload.version >= 3 {
            guard let rawSections = payload.includedSections else {
                throw BackupError.missingSections
            }
            var parsed = Set<BackupSection>()
            for key in rawSections {
                guard let section = BackupSection(rawValue: key) else {
                    throw BackupError.unknownSection(key)
                }
                parsed.insert(section)
            }
            guard !parsed.isEmpty else {
                throw BackupError.emptySections
            }
            sections = parsed
        } else {
            sections = BackupSection.all
        }
        return (payload, sections)
    }

    private static func normalizedSettings(
        for payload: BackupPayload,
        sections: Set<BackupSection>,
        locationIDs: Set<UUID>
    ) -> BackupSettings? {
        guard sections.contains(.settings), let raw = payload.settings else { return nil }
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

    private static func validateReferences(
        locations: [LocationBackup],
        rooms: [RoomBackup],
        members: [MemberBackup],
        plans: [PlanBackup],
        memberships: [MembershipBackup],
        checkIns: [CheckInBackup],
        payments: [PaymentBackup],
        courses: [CourseBackup],
        sessions: [SessionBackup],
        bookings: [BookingBackup],
        instructors: [InstructorBackup],
        staff: [StaffBackup]
    ) throws {
        let locationIDs = Set(locations.map { $0.id })
        let roomIDs = Set(rooms.map { $0.id })
        let memberIDs = Set(members.map { $0.id })
        let planIDs = Set(plans.map { $0.id })
        let membershipIDs = Set(memberships.map { $0.id })
        let courseIDs = Set(courses.map { $0.id })
        let sessionIDs = Set(sessions.map { $0.id })
        let instructorIDs = Set(instructors.map { $0.id })

        var problems: [String] = []
        func add(_ message: String) {
            if !problems.contains(message) {
                problems.append(message)
            }
        }
        func requireRef(_ id: UUID?, _ valid: Set<UUID>, _ message: String) {
            if let id, !valid.contains(id) {
                add(message)
            }
        }

        for room in rooms {
            requireRef(room.locationID, locationIDs, "Sala '\(room.name)': sede mancante")
        }
        for member in members {
            if member.allowedLocationIDs.contains(where: { !locationIDs.contains($0) }) {
                add("Iscritto '\(member.firstName) \(member.lastName)': sede consentita mancante")
            }
        }
        for plan in plans {
            if plan.allowedLocationIDs.contains(where: { !locationIDs.contains($0) }) {
                add("Piano '\(plan.name)': sede consentita mancante")
            }
        }
        for membership in memberships {
            requireRef(membership.memberID, memberIDs, "Abbonamento \(membership.id): iscritto mancante")
            requireRef(membership.planID, planIDs, "Abbonamento \(membership.id): piano mancante")
            requireRef(membership.purchasedAtLocationID, locationIDs, "Abbonamento \(membership.id): sede di acquisto mancante")
        }
        for checkIn in checkIns {
            requireRef(checkIn.memberID, memberIDs, "Ingresso \(checkIn.id): iscritto mancante")
            requireRef(checkIn.membershipID, membershipIDs, "Ingresso \(checkIn.id): abbonamento mancante")
            requireRef(checkIn.locationID, locationIDs, "Ingresso \(checkIn.id): sede mancante")
            requireRef(checkIn.courseSessionID, sessionIDs, "Ingresso \(checkIn.id): lezione mancante")
        }
        for payment in payments {
            requireRef(payment.memberID, memberIDs, "Pagamento \(payment.id): iscritto mancante")
            requireRef(payment.membershipID, membershipIDs, "Pagamento \(payment.id): abbonamento mancante")
            requireRef(payment.locationID, locationIDs, "Pagamento \(payment.id): sede mancante")
        }
        for course in courses {
            requireRef(course.locationID, locationIDs, "Corso '\(course.name)': sede mancante")
            requireRef(course.roomID, roomIDs, "Corso '\(course.name)': sala mancante")
            requireRef(course.instructorID, instructorIDs, "Corso '\(course.name)': istruttore mancante")
        }
        for session in sessions {
            requireRef(session.courseID, courseIDs, "Lezione \(session.id): corso mancante")
            requireRef(session.roomID, roomIDs, "Lezione \(session.id): sala mancante")
            requireRef(session.instructorID, instructorIDs, "Lezione \(session.id): istruttore mancante")
        }
        for booking in bookings {
            requireRef(booking.sessionID, sessionIDs, "Prenotazione \(booking.id): lezione mancante")
            requireRef(booking.memberID, memberIDs, "Prenotazione \(booking.id): iscritto mancante")
        }
        for instructor in instructors {
            if instructor.locationIDs.contains(where: { !locationIDs.contains($0) }) {
                add("Istruttore '\(instructor.firstName) \(instructor.lastName)': sede mancante")
            }
        }
        for user in staff {
            requireRef(user.locationID, locationIDs, "Operatore '\(user.name)': sede mancante")
        }

        if !problems.isEmpty {
            throw BackupError.referenceProblems(problems)
        }
    }

    // MARK: - Snapshot

    private static func snapshot(_ context: ModelContext) throws -> BackupSnapshot {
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

        return BackupSnapshot(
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
            }
        )
    }

    // MARK: - Section reconciliation

    private static func dictionary<T>(_ items: [T], key: (T) -> UUID) -> [UUID: T] {
        var result: [UUID: T] = [:]
        for item in items {
            result[key(item)] = item
        }
        return result
    }

    private static func deleteRemoved<T: PersistentModel>(
        _ existing: [T],
        keeping ids: Set<UUID>,
        id: (T) -> UUID,
        context: ModelContext
    ) {
        for item in existing where !ids.contains(id(item)) {
            context.delete(item)
        }
    }

    private static func reconcileLocations(
        _ dtos: [LocationBackup],
        existing: [Location],
        context: ModelContext
    ) -> [UUID: Location] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Location] = [:]
        for dto in dtos {
            let location: Location
            if let found = byId[dto.id] {
                location = found
            } else {
                location = Location(id: dto.id, name: dto.name)
                context.insert(location)
            }
            location.name = dto.name
            location.address = dto.address
            location.city = dto.city
            location.postalCode = dto.postalCode
            location.phone = dto.phone
            location.email = dto.email
            location.colorHex = dto.colorHex
            location.openingHours = dto.openingHours
            location.singleEntryPrice = dto.singleEntryPrice
            location.isActive = dto.isActive
            location.createdAt = dto.createdAt
            result[dto.id] = location
        }
        return result
    }

    private static func reconcileInstructors(
        _ dtos: [InstructorBackup],
        existing: [Instructor],
        context: ModelContext
    ) -> [UUID: Instructor] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Instructor] = [:]
        for dto in dtos {
            let instructor: Instructor
            if let found = byId[dto.id] {
                instructor = found
            } else {
                instructor = Instructor(id: dto.id, firstName: dto.firstName, lastName: dto.lastName)
                context.insert(instructor)
            }
            instructor.firstName = dto.firstName
            instructor.lastName = dto.lastName
            instructor.phone = dto.phone
            instructor.email = dto.email
            instructor.colorHex = dto.colorHex
            instructor.locationIDs = dto.locationIDs
            instructor.isActive = dto.isActive
            instructor.notes = dto.notes
            instructor.createdAt = dto.createdAt
            result[dto.id] = instructor
        }
        return result
    }

    private static func reconcileRooms(
        _ dtos: [RoomBackup],
        existing: [Room],
        locations: [UUID: Location],
        context: ModelContext
    ) -> [UUID: Room] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Room] = [:]
        for dto in dtos {
            let room: Room
            if let found = byId[dto.id] {
                room = found
            } else {
                room = Room(id: dto.id, name: dto.name)
                context.insert(room)
            }
            room.name = dto.name
            room.capacity = dto.capacity
            room.location = dto.locationID.flatMap { locations[$0] }
            result[dto.id] = room
        }
        return result
    }

    private static func reconcilePlans(
        _ dtos: [PlanBackup],
        existing: [MembershipPlan],
        context: ModelContext
    ) -> [UUID: MembershipPlan] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: MembershipPlan] = [:]
        for dto in dtos {
            let plan: MembershipPlan
            if let found = byId[dto.id] {
                plan = found
            } else {
                plan = MembershipPlan(id: dto.id, name: dto.name, type: dto.type, price: dto.price)
                context.insert(plan)
            }
            plan.name = dto.name
            plan.type = dto.type
            plan.price = dto.price
            plan.credits = dto.credits
            plan.durationDays = dto.durationDays
            plan.validityDays = dto.validityDays
            plan.graceDays = dto.graceDays
            plan.maxFreezes = dto.maxFreezes
            plan.allowedLocationIDs = dto.allowedLocationIDs
            plan.colorHex = dto.colorHex
            plan.notes = dto.notes
            plan.isActive = dto.isActive
            plan.createdAt = dto.createdAt
            result[dto.id] = plan
        }
        return result
    }

    private static func reconcileMembers(
        _ dtos: [MemberBackup],
        existing: [Member],
        context: ModelContext
    ) -> [UUID: Member] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Member] = [:]
        for dto in dtos {
            let member: Member
            if let found = byId[dto.id] {
                member = found
            } else {
                member = Member(id: dto.id, firstName: dto.firstName, lastName: dto.lastName)
                context.insert(member)
            }
            member.firstName = dto.firstName
            member.lastName = dto.lastName
            member.phone = dto.phone
            member.email = dto.email
            member.birthDate = dto.birthDate
            member.taxCode = dto.taxCode
            member.cardCode = dto.cardCode
            member.photoData = dto.photoData
            member.isActive = dto.isActive
            member.allowedLocationIDs = dto.allowedLocationIDs
            member.gdprConsent = dto.gdprConsent
            member.marketingConsent = dto.marketingConsent
            member.notes = dto.notes
            member.createdAt = dto.createdAt
            result[dto.id] = member
        }
        return result
    }

    private static func reconcileMemberships(
        _ dtos: [MembershipBackup],
        existing: [Membership],
        members: [UUID: Member],
        plans: [UUID: MembershipPlan],
        context: ModelContext
    ) -> [UUID: Membership] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Membership] = [:]
        for dto in dtos {
            let membership: Membership
            if let found = byId[dto.id] {
                membership = found
            } else {
                membership = Membership(id: dto.id, startDate: dto.startDate)
                context.insert(membership)
            }
            membership.member = dto.memberID.flatMap { members[$0] }
            membership.plan = dto.planID.flatMap { plans[$0] }
            membership.startDate = dto.startDate
            membership.endDate = dto.endDate
            membership.creditsRemaining = dto.creditsRemaining
            membership.pricePaid = dto.pricePaid
            membership.purchasedAtLocationID = dto.purchasedAtLocationID
            membership.isSuspended = dto.isSuspended
            membership.suspendedAt = dto.suspendedAt
            membership.freezeCount = dto.freezeCount
            membership.isCancelled = dto.isCancelled
            membership.graceDays = dto.graceDays
            membership.notes = dto.notes
            membership.createdAt = dto.createdAt
            result[dto.id] = membership
        }
        return result
    }

    private static func reconcileCourses(
        _ dtos: [CourseBackup],
        existing: [Course],
        locations: [UUID: Location],
        rooms: [UUID: Room],
        instructors: [UUID: Instructor],
        context: ModelContext
    ) -> [UUID: Course] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Course] = [:]
        for dto in dtos {
            let course: Course
            if let found = byId[dto.id] {
                course = found
            } else {
                course = Course(id: dto.id, name: dto.name)
                context.insert(course)
            }
            course.name = dto.name
            course.details = dto.details
            course.colorHex = dto.colorHex
            course.location = dto.locationID.flatMap { locations[$0] }
            course.room = dto.roomID.flatMap { rooms[$0] }
            course.instructor = dto.instructorID.flatMap { instructors[$0] }
            course.capacity = dto.capacity
            course.durationMinutes = dto.durationMinutes
            course.weekday = dto.weekday
            course.startHour = dto.startHour
            course.startMinute = dto.startMinute
            course.isActive = dto.isActive
            course.createdAt = dto.createdAt
            result[dto.id] = course
        }
        return result
    }

    private static func reconcileSessions(
        _ dtos: [SessionBackup],
        existing: [CourseSession],
        courses: [UUID: Course],
        rooms: [UUID: Room],
        instructors: [UUID: Instructor],
        context: ModelContext
    ) -> [UUID: CourseSession] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: CourseSession] = [:]
        for dto in dtos {
            let session: CourseSession
            if let found = byId[dto.id] {
                session = found
            } else {
                session = CourseSession(id: dto.id, startDate: dto.startDate, endDate: dto.endDate)
                context.insert(session)
            }
            session.startDate = dto.startDate
            session.endDate = dto.endDate
            session.course = dto.courseID.flatMap { courses[$0] }
            session.room = dto.roomID.flatMap { rooms[$0] }
            session.instructor = dto.instructorID.flatMap { instructors[$0] }
            session.capacityOverride = dto.capacityOverride
            session.isCancelled = dto.isCancelled
            session.notes = dto.notes
            result[dto.id] = session
        }
        return result
    }

    private static func reconcileBookings(
        _ dtos: [BookingBackup],
        existing: [Booking],
        sessions: [UUID: CourseSession],
        members: [UUID: Member],
        context: ModelContext
    ) -> [UUID: Booking] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Booking] = [:]
        for dto in dtos {
            let booking: Booking
            if let found = byId[dto.id] {
                booking = found
            } else {
                booking = Booking(id: dto.id, createdAt: dto.createdAt)
                context.insert(booking)
            }
            booking.createdAt = dto.createdAt
            booking.status = dto.status
            booking.session = dto.sessionID.flatMap { sessions[$0] }
            booking.member = dto.memberID.flatMap { members[$0] }
            booking.note = dto.note
            result[dto.id] = booking
        }
        return result
    }

    private static func reconcileCheckIns(
        _ dtos: [CheckInBackup],
        existing: [CheckIn],
        members: [UUID: Member],
        memberships: [UUID: Membership],
        context: ModelContext
    ) -> [UUID: CheckIn] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: CheckIn] = [:]
        for dto in dtos {
            let checkIn: CheckIn
            if let found = byId[dto.id] {
                checkIn = found
            } else {
                checkIn = CheckIn(id: dto.id, date: dto.date, kind: dto.kind)
                context.insert(checkIn)
            }
            checkIn.date = dto.date
            checkIn.kind = dto.kind
            checkIn.member = dto.memberID.flatMap { members[$0] }
            checkIn.membership = dto.membershipID.flatMap { memberships[$0] }
            checkIn.locationID = dto.locationID
            checkIn.amountPaid = dto.amountPaid
            checkIn.operatorName = dto.operatorName
            checkIn.note = dto.note
            checkIn.courseSessionID = dto.courseSessionID
            result[dto.id] = checkIn
        }
        return result
    }

    private static func reconcilePayments(
        _ dtos: [PaymentBackup],
        existing: [Payment],
        members: [UUID: Member],
        memberships: [UUID: Membership],
        context: ModelContext
    ) -> [UUID: Payment] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: Payment] = [:]
        for dto in dtos {
            let payment: Payment
            if let found = byId[dto.id] {
                payment = found
            } else {
                payment = Payment(id: dto.id, date: dto.date)
                context.insert(payment)
            }
            payment.date = dto.date
            payment.amount = dto.amount
            payment.method = dto.method
            payment.member = dto.memberID.flatMap { members[$0] }
            payment.membership = dto.membershipID.flatMap { memberships[$0] }
            payment.locationID = dto.locationID
            payment.receiptNumber = dto.receiptNumber
            payment.kind = dto.kind
            payment.note = dto.note
            result[dto.id] = payment
        }
        return result
    }

    private static func reconcileStaff(
        _ dtos: [StaffBackup],
        existing: [StaffUser],
        context: ModelContext
    ) -> [UUID: StaffUser] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: StaffUser] = [:]
        for dto in dtos {
            let user: StaffUser
            if let found = byId[dto.id] {
                user = found
            } else {
                user = StaffUser(id: dto.id, name: dto.name, role: dto.role)
                context.insert(user)
            }
            user.name = dto.name
            user.role = dto.role
            user.locationID = dto.locationID
            user.isActive = dto.isActive
            user.createdAt = dto.createdAt
            result[dto.id] = user
        }
        return result
    }

    private static func reconcileAudits(
        _ dtos: [AuditBackup],
        existing: [AuditLog],
        context: ModelContext
    ) -> [UUID: AuditLog] {
        let byId = dictionary(existing, key: { $0.id })
        var result: [UUID: AuditLog] = [:]
        for dto in dtos {
            let audit: AuditLog
            if let found = byId[dto.id] {
                audit = found
            } else {
                audit = AuditLog(id: dto.id, date: dto.date)
                context.insert(audit)
            }
            audit.date = dto.date
            audit.actor = dto.actor
            audit.action = dto.action
            audit.details = dto.details
            result[dto.id] = audit
        }
        return result
    }

    // MARK: - Deletion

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

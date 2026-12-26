import Foundation

enum PlanType: String, Codable, CaseIterable, Identifiable {
    case credits
    case time

    var id: String { rawValue }

    var title: String {
        switch self {
        case .credits: return "A ingressi"
        case .time: return "A tempo"
        }
    }

    var shortDescription: String {
        switch self {
        case .credits: return "Numero di ingressi prestabilito"
        case .time: return "Accesso illimitato fino alla scadenza"
        }
    }

    var icon: String {
        switch self {
        case .credits: return "ticket"
        case .time: return "calendar"
        }
    }
}

enum MembershipStatus: String, Codable, CaseIterable, Identifiable {
    case active
    case expiring
    case expired
    case exhausted
    case suspended
    case cancelled

    var id: String { rawValue }

    var title: String {
        switch self {
        case .active: return "Attivo"
        case .expiring: return "In scadenza"
        case .expired: return "Scaduto"
        case .exhausted: return "Esaurito"
        case .suspended: return "Sospeso"
        case .cancelled: return "Annullato"
        }
    }

    var icon: String {
        switch self {
        case .active: return "checkmark.seal.fill"
        case .expiring: return "clock.badge.exclamationmark"
        case .expired: return "xmark.seal.fill"
        case .exhausted: return "ticket"
        case .suspended: return "pause.circle.fill"
        case .cancelled: return "nosign"
        }
    }
}

enum PaymentMethod: String, Codable, CaseIterable, Identifiable {
    case cash
    case card
    case bankTransfer
    case other

    var id: String { rawValue }

    var title: String {
        switch self {
        case .cash: return "Contanti"
        case .card: return "Carta"
        case .bankTransfer: return "Bonifico"
        case .other: return "Altro"
        }
    }

    var icon: String {
        switch self {
        case .cash: return "banknote"
        case .card: return "creditcard"
        case .bankTransfer: return "arrow.left.arrow.right"
        case .other: return "ellipsis.circle"
        }
    }
}

enum CheckInKind: String, Codable, CaseIterable, Identifiable {
    case membership
    case singleEntry
    case course

    var id: String { rawValue }

    var title: String {
        switch self {
        case .membership: return "Abbonamento"
        case .singleEntry: return "Ingresso singolo"
        case .course: return "Corso"
        }
    }
}

enum BookingStatus: String, Codable, CaseIterable, Identifiable {
    case confirmed
    case waitlist
    case attended
    case cancelled
    case noShow

    var id: String { rawValue }

    var title: String {
        switch self {
        case .confirmed: return "Confermata"
        case .waitlist: return "Lista d'attesa"
        case .attended: return "Presente"
        case .cancelled: return "Annullata"
        case .noShow: return "Assente"
        }
    }

    var isActive: Bool {
        self == .confirmed || self == .waitlist || self == .attended
    }
}

enum StaffRole: String, Codable, CaseIterable, Identifiable {
    case owner
    case receptionist
    case instructor

    var id: String { rawValue }

    var title: String {
        switch self {
        case .owner: return "Titolare"
        case .receptionist: return "Reception"
        case .instructor: return "Istruttore"
        }
    }

    var icon: String {
        switch self {
        case .owner: return "crown"
        case .receptionist: return "person.at.desk"
        case .instructor: return "figure.run"
        }
    }
}

import Foundation
import SwiftData

enum AppError: LocalizedError, Equatable {
    case memberInactive
    case noActiveMembership
    case membershipExpired
    case noCredits
    case wrongLocation
    case alreadyCheckedIn
    case missingMember
    case missingPlan
    case missingLocation
    case conflict(String)
    case generic(String)

    var errorDescription: String? {
        switch self {
        case .memberInactive:
            return "L'iscritto è sospeso o disattivato."
        case .noActiveMembership:
            return "Nessun abbonamento attivo. Vendi un ingresso singolo o un nuovo abbonamento."
        case .membershipExpired:
            return "L'abbonamento è scaduto."
        case .noCredits:
            return "Crediti esauriti per questo abbonamento."
        case .wrongLocation:
            return "L'abbonamento non è valido in questa sede."
        case .alreadyCheckedIn:
            return "Ingresso già registrato oggi in questa sede."
        case .missingMember:
            return "Seleziona un iscritto."
        case .missingPlan:
            return "Seleziona un piano."
        case .missingLocation:
            return "Seleziona una sede."
        case .conflict(let message):
            return message
        case .generic(let message):
            return message
        }
    }
}

struct AuditService {
    static func log(_ action: String, details: String, actor: String, context: ModelContext) {
        let entry = AuditLog(date: .now, actor: actor, action: action, details: details)
        context.insert(entry)
        try? context.save()
    }
}

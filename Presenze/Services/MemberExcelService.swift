import Foundation
import SwiftData

struct MemberImportResult: Equatable {
    let createdMembers: Int
    let updatedMembers: Int
    let createdMemberships: Int
    let updatedMemberships: Int
    let createdPlans: Int

    var summary: String {
        var text = "Iscritti: \(createdMembers + updatedMembers) elaborati (\(createdMembers) nuovi, \(updatedMembers) aggiornati)"
        if createdMemberships + updatedMemberships > 0 {
            text += " · abbonamenti: \(createdMemberships) nuovi, \(updatedMemberships) aggiornati"
        }
        if createdPlans > 0 {
            text += " · \(createdPlans) piani creati"
        }
        return text
    }
}

struct MemberImportError: LocalizedError {
    let errors: [String]

    var errorDescription: String? {
        var lines = Array(errors.prefix(8))
        if errors.count > 8 {
            lines.append("… e altri \(errors.count - 8) errori.")
        }
        return lines.joined(separator: "\n")
    }
}

/**
 Export/import Excel dell'elenco iscritti con tutti i dettagli:
 anagrafica, sedi, consensi, abbonamento attivo, scadenze, accessi e pagamenti.
 L'import legge il foglio "Iscritti", valida tutto prima di scrivere e aggiorna/crea
 iscritti, abbonamenti attivi e piani mancanti.
 */
enum MemberExcelService {

    static let sheetMembers = "Iscritti"
    static let sheetMemberships = "Abbonamenti"
    static let sheetCheckIns = "Accessi"
    static let sheetPayments = "Pagamenti"

    static let memberHeaders: [String] = [
        "Nome", "Cognome", "Telefono", "Email", "Data di nascita", "Codice fiscale", "Codice tessera",
        "Stato iscritto", "Sedi abilitate", "Consenso privacy", "Consenso marketing", "Data iscrizione", "Note",
        "Abbonamento attivo", "Stato abbonamento", "Tipo piano", "Crediti residui", "Crediti inclusi",
        "Inizio abbonamento attivo", "Scadenza abbonamento attivo", "Giorni residui", "Prezzo abbonamento attivo",
        "Abbonamenti attivi", "Abbonamenti totali", "Accessi totali", "Accessi ultimi 30 giorni",
        "Ultimo accesso", "Totale pagato"
    ]

    private static let membershipHeaders: [String] = [
        "Codice tessera", "Nome", "Cognome", "Piano", "Tipo piano", "Stato", "Crediti residui", "Crediti inclusi",
        "Data inizio", "Data scadenza", "Giorni residui", "Prezzo pagato", "Sede acquisto", "Sospeso",
        "Data sospensione", "Congelamenti", "Annullato", "Giorni tolleranza", "Note", "Creato il"
    ]

    private static let checkInHeaders: [String] = [
        "Data e ora", "Codice tessera", "Nome", "Cognome", "Tipo ingresso", "Sede", "Importo", "Operatore", "Note"
    ]

    private static let paymentHeaders: [String] = [
        "Data e ora", "Codice tessera", "Nome", "Cognome", "Importo", "Metodo", "Tipo", "Sede", "Ricevuta", "Note"
    ]

    // MARK: - Export

    static func export(context: ModelContext, at: Date = .now) throws -> Data {
        let locations = try context.fetch(FetchDescriptor<Location>())
        let members = try context.fetch(FetchDescriptor<Member>())
        let memberships = try context.fetch(FetchDescriptor<Membership>())
        let checkIns = try context.fetch(FetchDescriptor<CheckIn>())
        let payments = try context.fetch(FetchDescriptor<Payment>())

        let locationByID = Dictionary(uniqueKeysWithValues: locations.map { ($0.id, $0) })
        let memberByID = Dictionary(uniqueKeysWithValues: members.map { ($0.id, $0) })

        let sortedMembers = members.sorted { lhs, rhs in
            let leftLast = lhs.lastName.lowercased()
            let rightLast = rhs.lastName.lowercased()
            if leftLast != rightLast { return leftLast < rightLast }
            let leftFirst = lhs.firstName.lowercased()
            let rightFirst = rhs.firstName.lowercased()
            if leftFirst != rightFirst { return leftFirst < rightFirst }
            return lhs.id.uuidString < rhs.id.uuidString
        }

        var memberRows: [[XlsxCell]] = [memberHeaders.map { .text($0) }]
        for member in sortedMembers {
            let locationNames = member.allowedLocationIDs.compactMap { locationByID[$0]?.name }
            let locationsText = locationNames.joined(separator: "; ")
            let memberMemberships = member.memberships
            let active = activeMembership(of: member, at: at)
            let plan = active?.plan
            let activeCount = memberMemberships.filter { isUsable($0, at: at) }.count
            let memberCheckIns = member.checkIns
            let recentCheckIns = memberCheckIns.filter { $0.date >= at.addingTimeInterval(-30 * 86_400) }.count
            let lastCheckIn = memberCheckIns.max { $0.date < $1.date }
            let totalPaid = member.payments.reduce(0.0) { $0 + $1.amount }

            var creditsRemainingCell: XlsxCell = .empty
            var creditsIncludedCell: XlsxCell = .empty
            if plan?.type == .credits {
                if let active {
                    creditsRemainingCell = .int(active.creditsRemaining)
                }
                creditsIncludedCell = .int(plan?.credits ?? 0)
            }

            var remainingCell: XlsxCell = .empty
            if let active, let remaining = daysRemaining(active, at: at) {
                remainingCell = .int(remaining)
            }

            memberRows.append([
                .text(member.firstName),
                .text(member.lastName),
                .text(member.phone),
                .text(member.email),
                .text(member.birthDate?.shortDate ?? ""),
                .text(member.taxCode),
                .text(member.cardCode),
                .text(member.isActive ? "Attivo" : "Sospeso"),
                .text(locationsText),
                .text(member.gdprConsent ? "Sì" : "No"),
                .text(member.marketingConsent ? "Sì" : "No"),
                .text(member.createdAt.shortDate),
                .text(member.notes),
                .text(plan?.name ?? ""),
                .text(active.map { status(of: $0, at: at).title } ?? ""),
                .text(plan?.type.title ?? ""),
                creditsRemainingCell,
                creditsIncludedCell,
                .text(active?.startDate.shortDate ?? ""),
                .text(active?.endDate?.shortDate ?? ""),
                remainingCell,
                active.map { XlsxCell.double($0.pricePaid) } ?? .empty,
                .int(activeCount),
                .int(memberMemberships.count),
                .int(memberCheckIns.count),
                .int(recentCheckIns),
                .text(lastCheckIn.map { "\($0.date.shortDate) \($0.date.shortTime)" } ?? ""),
                .double(totalPaid)
            ])
        }

        var membershipRows: [[XlsxCell]] = [membershipHeaders.map { .text($0) }]
        let sortedMemberships = memberships.sorted { lhs, rhs in
            let leftMember = memberByID[lhs.member?.id ?? UUID()]
            let rightMember = memberByID[rhs.member?.id ?? UUID()]
            let leftLast = leftMember?.lastName.lowercased() ?? ""
            let rightLast = rightMember?.lastName.lowercased() ?? ""
            if leftLast != rightLast { return leftLast < rightLast }
            let leftFirst = leftMember?.firstName.lowercased() ?? ""
            let rightFirst = rightMember?.firstName.lowercased() ?? ""
            if leftFirst != rightFirst { return leftFirst < rightFirst }
            return lhs.startDate > rhs.startDate
        }
        for membership in sortedMemberships {
            let member = membership.member
            let plan = membership.plan
            let location = membership.purchasedAtLocationID.flatMap { locationByID[$0] }
            var creditsIncludedCell: XlsxCell = .empty
            if let plan {
                creditsIncludedCell = .int(plan.credits)
            }
            var remainingCell: XlsxCell = .empty
            if let remaining = daysRemaining(membership, at: at) {
                remainingCell = .int(remaining)
            }
            membershipRows.append([
                .text(member?.cardCode ?? ""),
                .text(member?.firstName ?? ""),
                .text(member?.lastName ?? ""),
                .text(plan?.name ?? ""),
                .text(plan?.type.title ?? ""),
                .text(status(of: membership, at: at).title),
                .int(membership.creditsRemaining),
                creditsIncludedCell,
                .text(membership.startDate.shortDate),
                .text(membership.endDate?.shortDate ?? ""),
                remainingCell,
                .double(membership.pricePaid),
                .text(location?.name ?? ""),
                .text(membership.isSuspended ? "Sì" : "No"),
                .text(membership.suspendedAt?.shortDate ?? ""),
                .int(membership.freezeCount),
                .text(membership.isCancelled ? "Sì" : "No"),
                .int(membership.graceDays),
                .text(membership.notes),
                .text(membership.createdAt.shortDate)
            ])
        }

        var checkInRows: [[XlsxCell]] = [checkInHeaders.map { .text($0) }]
        for checkIn in checkIns.sorted(by: { $0.date > $1.date }) {
            let member = checkIn.member
            checkInRows.append([
                .text("\(checkIn.date.shortDate) \(checkIn.date.shortTime)"),
                .text(member?.cardCode ?? ""),
                .text(member?.firstName ?? ""),
                .text(member?.lastName ?? ""),
                .text(checkIn.kind.title),
                .text(checkIn.locationID.flatMap { locationByID[$0]?.name } ?? ""),
                .double(checkIn.amountPaid),
                .text(checkIn.operatorName),
                .text(checkIn.note)
            ])
        }

        var paymentRows: [[XlsxCell]] = [paymentHeaders.map { .text($0) }]
        for payment in payments.sorted(by: { $0.date > $1.date }) {
            let member = payment.member
            paymentRows.append([
                .text("\(payment.date.shortDate) \(payment.date.shortTime)"),
                .text(member?.cardCode ?? ""),
                .text(member?.firstName ?? ""),
                .text(member?.lastName ?? ""),
                .double(payment.amount),
                .text(payment.method.title),
                .text(payment.kindDescription),
                .text(payment.locationID.flatMap { locationByID[$0]?.name } ?? ""),
                .text(payment.receiptNumber),
                .text(payment.note)
            ])
        }

        return try XlsxWriter.write(sheets: [
            XlsxSheet(name: sheetMembers, rows: memberRows),
            XlsxSheet(name: sheetMemberships, rows: membershipRows),
            XlsxSheet(name: sheetCheckIns, rows: checkInRows),
            XlsxSheet(name: sheetPayments, rows: paymentRows)
        ])
    }

    // MARK: - Import

    private struct NewPlanDraft {
        let key: String
        let name: String
        let type: PlanType
        let price: Double
        let credits: Int
        let durationDays: Int
        let validityDays: Int
        let graceDays: Int
        let createdAt: Date
    }

    private struct MemberDraft {
        let id: UUID
        let firstName: String
        let lastName: String
        let phone: String
        let email: String
        let birthDate: Date?
        let taxCode: String
        let cardCode: String
        let isActive: Bool
        let allowedLocationIDs: [UUID]
        let gdprConsent: Bool
        let marketingConsent: Bool
        let notes: String
        let createdAt: Date
    }

    private struct MemberUpdate {
        let member: Member
        let draft: MemberDraft
    }

    private struct MembershipDraft {
        let existing: Membership?
        let memberID: UUID
        let planKey: String
        let startDate: Date
        let endDate: Date?
        let creditsRemaining: Int
        let pricePaid: Double
        let isSuspended: Bool
        let isCancelled: Bool
        let graceDays: Int
        let createdAt: Date
    }

    static func `import`(
        data: Data,
        actor: String = "Sistema",
        at: Date = .now,
        context: ModelContext
    ) throws -> MemberImportResult {
        let workbook = try XlsxReader.read(data)
        let sheet = workbook.first(where: { $0.name.trimmed.caseInsensitiveCompare(sheetMembers) == .orderedSame }) ?? workbook[0]
        let rows = sheet.rows

        guard let headerIndex = rows.firstIndex(where: { row in
            let keys = Set(row.map { headerKey($0) })
            return keys.contains("nome") && keys.contains("cognome")
        }) else {
            throw MemberImportError(errors: ["Intestazioni non valide: servono almeno le colonne Nome e Cognome."])
        }

        var columns: [String: Int] = [:]
        for (index, cell) in rows[headerIndex].enumerated() {
            guard let field = headerFields[headerKey(cell)] else { continue }
            if columns[field] == nil { columns[field] = index }
        }

        let locations = try context.fetch(FetchDescriptor<Location>())
        let existingMembers = try context.fetch(FetchDescriptor<Member>())
        let existingPlans = try context.fetch(FetchDescriptor<MembershipPlan>())
        let existingMemberships = try context.fetch(FetchDescriptor<Membership>())

        var locationsByName: [String: Location] = [:]
        for location in locations {
            locationsByName[normalizeText(location.name)] = location
        }

        var existingCards: [String: Member] = [:]
        var existingTaxCodes: [String: [Member]] = [:]
        var existingEmails: [String: [Member]] = [:]
        for member in existingMembers {
            let card = member.cardCode.trimmed.uppercased()
            if !card.isEmpty { existingCards[card] = member }
            let tax = member.taxCode.trimmed.uppercased()
            if !tax.isEmpty { existingTaxCodes[tax, default: []].append(member) }
            let email = member.email.trimmed.lowercased()
            if !email.isEmpty { existingEmails[email, default: []].append(member) }
        }

        var plansByKey: [String: MembershipPlan] = [:]
        for plan in existingPlans {
            plansByKey[planKey(plan.name)] = plan
        }
        var pendingNewPlans: [String: NewPlanDraft] = [:]
        var usedCardsInFile: Set<String> = []
        var matchedExistingIDs: Set<UUID> = []
        var fileTaxCodes: [String: Int] = [:]
        var fileEmails: [String: Int] = [:]
        var errors: [String] = []

        var newMemberDrafts: [MemberDraft] = []
        var updatedMemberDrafts: [MemberUpdate] = []
        var newMembershipDrafts: [MembershipDraft] = []
        var updatedMembershipDrafts: [MembershipDraft] = []

        let atStart = at.startOfDay

        func raw(_ row: [String], _ field: String) -> String? {
            guard let index = columns[field] else { return nil }
            guard index < row.count else { return "" }
            return row[index].trimmed
        }

        let dataRows = Array(rows.dropFirst(headerIndex + 1))
        for (offset, row) in dataRows.enumerated() {
            if row.allSatisfy({ $0.trimmed.isEmpty }) { continue }
            let rowNumber = headerIndex + offset + 2
            let errorCountBefore = errors.count
            let fail: (String) -> Void = { message in
                errors.append("Riga \(rowNumber): \(message)")
            }

            let rowCard = (raw(row, "cardCode") ?? "").trimmed.uppercased()
            let rowTax = (raw(row, "taxCode") ?? "").trimmed.uppercased()
            let rowEmail = (raw(row, "email") ?? "").trimmed.lowercased()

            var existing: Member?
            if !rowCard.isEmpty { existing = existingCards[rowCard] }
            if existing == nil && !rowTax.isEmpty {
                let matches = existingTaxCodes[rowTax] ?? []
                if matches.count == 1 {
                    existing = matches[0]
                } else if matches.count > 1 {
                    fail("il codice fiscale \(rowTax) corrisponde a più iscritti.")
                }
            }
            if existing == nil && !rowEmail.isEmpty {
                let matches = existingEmails[rowEmail] ?? []
                if matches.count == 1 {
                    existing = matches[0]
                } else if matches.count > 1 {
                    fail("l'email \(rowEmail) corrisponde a più iscritti.")
                }
            }
            if let existing, matchedExistingIDs.contains(existing.id) {
                fail("l'iscritto \(existing.firstName) \(existing.lastName) compare più volte nel file.")
            }

            let memberID = existing?.id ?? UUID()

            var cardCode = existing?.cardCode ?? ""
            if columns["cardCode"] != nil {
                if let existing, rowCard.isEmpty {
                    cardCode = existing.cardCode
                } else {
                    cardCode = rowCard
                }
            }
            if cardCode.isEmpty {
                cardCode = generateCardCode(used: Set(existingCards.keys).union(usedCardsInFile))
            }
            let cardKey = cardCode.uppercased()
            if !rowCard.isEmpty {
                if usedCardsInFile.contains(cardKey) {
                    fail("codice tessera \(cardCode) duplicato nel file.")
                }
                if let owner = existingCards[cardKey], owner.id != existing?.id {
                    fail("il codice tessera \(cardCode) è già usato da \(owner.firstName) \(owner.lastName).")
                }
            }

            let firstName = raw(row, "firstName") ?? existing?.firstName ?? ""
            let lastName = raw(row, "lastName") ?? existing?.lastName ?? ""
            if firstName.isEmpty { fail("inserisci il nome.") }
            if lastName.isEmpty { fail("inserisci il cognome.") }

            let phone = raw(row, "phone") ?? existing?.phone ?? ""
            let email = raw(row, "email") ?? existing?.email ?? ""
            let taxCode = (raw(row, "taxCode") ?? existing?.taxCode ?? "").uppercased()

            if existing == nil {
                if !rowTax.isEmpty, let previous = fileTaxCodes[rowTax] {
                    fail("codice fiscale \(rowTax) duplicato nel file (già presente alla riga \(previous)).")
                }
                if !rowEmail.isEmpty, let previous = fileEmails[rowEmail] {
                    fail("email \(rowEmail) duplicata nel file (già presente alla riga \(previous)).")
                }
            }

            let birthDate: Date?
            if columns["birthDate"] != nil {
                let value = raw(row, "birthDate") ?? ""
                if value.isEmpty {
                    birthDate = nil
                } else if let parsed = parseDate(value) {
                    birthDate = parsed
                } else {
                    fail("data di nascita non valida: \"\(value)\".")
                    birthDate = nil
                }
            } else {
                birthDate = existing?.birthDate
            }

            let createdAt: Date
            if columns["createdAt"] != nil {
                let value = raw(row, "createdAt") ?? ""
                if value.isEmpty {
                    createdAt = existing?.createdAt ?? atStart
                } else if let parsed = parseDate(value) {
                    createdAt = parsed
                } else {
                    fail("data iscrizione non valida: \"\(value)\".")
                    createdAt = existing?.createdAt ?? atStart
                }
            } else {
                createdAt = existing?.createdAt ?? atStart
            }

            let isActive: Bool
            if columns["active"] != nil {
                let value = raw(row, "active") ?? ""
                if value.isEmpty {
                    isActive = existing?.isActive ?? true
                } else if let parsed = parseBool(value) {
                    isActive = parsed
                } else {
                    fail("stato iscritto non valido: \"\(value)\" (usare Attivo/Sospeso).")
                    isActive = existing?.isActive ?? true
                }
            } else {
                isActive = existing?.isActive ?? true
            }

            let gdpr: Bool
            if columns["gdpr"] != nil {
                let value = raw(row, "gdpr") ?? ""
                if value.isEmpty {
                    gdpr = existing?.gdprConsent ?? false
                } else if let parsed = parseBool(value) {
                    gdpr = parsed
                } else {
                    fail("consenso privacy non valido: \"\(value)\" (usare Sì/No).")
                    gdpr = existing?.gdprConsent ?? false
                }
            } else {
                gdpr = existing?.gdprConsent ?? false
            }

            let marketing: Bool
            if columns["marketing"] != nil {
                let value = raw(row, "marketing") ?? ""
                if value.isEmpty {
                    marketing = existing?.marketingConsent ?? false
                } else if let parsed = parseBool(value) {
                    marketing = parsed
                } else {
                    fail("consenso marketing non valido: \"\(value)\" (usare Sì/No).")
                    marketing = existing?.marketingConsent ?? false
                }
            } else {
                marketing = existing?.marketingConsent ?? false
            }

            let notes = raw(row, "notes") ?? existing?.notes ?? ""

            var allowedLocationIDs = existing?.allowedLocationIDs ?? []
            if columns["locations"] != nil {
                let value = raw(row, "locations") ?? ""
                let normalized = normalizeText(value)
                if normalized.isEmpty || ["tutte le sedi", "tutte", "tutti", "-"].contains(normalized) {
                    allowedLocationIDs = []
                } else {
                    var ids: [UUID] = []
                    let separator: Character = value.contains(";") ? ";" : ","
                    let parts = value.split(separator: separator)
                        .map { String($0).trimmed }
                        .filter { !$0.isEmpty }
                    for part in parts {
                        if let location = locationsByName[normalizeText(part)] {
                            if !ids.contains(location.id) { ids.append(location.id) }
                        } else {
                            fail("sede \"\(part)\" non trovata.")
                        }
                    }
                    allowedLocationIDs = ids
                }
            }

            // Abbonamento attivo (facoltativo)
            var localNewPlan: NewPlanDraft?
            var newMembershipLocal: MembershipDraft?
            var updatedMembershipLocal: MembershipDraft?
            let activePlanRaw = raw(row, "activePlan") ?? ""
            if !activePlanRaw.isEmpty {
                let pKey = planKey(activePlanRaw)
                let startRaw = raw(row, "membershipStart") ?? ""
                let endRaw = raw(row, "membershipEnd") ?? ""
                let startDate: Date?
                if startRaw.isEmpty {
                    startDate = nil
                } else if let parsed = parseDate(startRaw) {
                    startDate = parsed
                } else {
                    fail("inizio abbonamento non valido: \"\(startRaw)\".")
                    startDate = nil
                }
                let endDate: Date?
                if endRaw.isEmpty {
                    endDate = nil
                } else if let parsed = parseDate(endRaw) {
                    endDate = parsed
                } else {
                    fail("scadenza abbonamento non valida: \"\(endRaw)\".")
                    endDate = nil
                }

                let creditsRemainingRaw = raw(row, "creditsRemaining") ?? ""
                let creditsTotalRaw = raw(row, "creditsIncluded") ?? ""
                let priceRaw = raw(row, "membershipPrice") ?? ""

                let creditsRemainingParsed: Int?
                if creditsRemainingRaw.isEmpty {
                    creditsRemainingParsed = nil
                } else if let value = Int(creditsRemainingRaw), value >= 0 {
                    creditsRemainingParsed = value
                } else {
                    fail("crediti residui non validi: \"\(creditsRemainingRaw)\".")
                    creditsRemainingParsed = nil
                }
                let creditsTotalParsed: Int?
                if creditsTotalRaw.isEmpty {
                    creditsTotalParsed = nil
                } else if let value = Int(creditsTotalRaw), value >= 0 {
                    creditsTotalParsed = value
                } else {
                    fail("crediti inclusi non validi: \"\(creditsTotalRaw)\".")
                    creditsTotalParsed = nil
                }
                let priceParsed: Double?
                if priceRaw.isEmpty {
                    priceParsed = nil
                } else if let value = parseAmount(priceRaw) {
                    priceParsed = value
                } else {
                    fail("prezzo abbonamento non valido: \"\(priceRaw)\".")
                    priceParsed = nil
                }

                var resolvedPlanType: PlanType = .time
                var resolvedPlanPrice = 0.0
                var resolvedPlanCredits = 0
                var resolvedPlanDuration = 30
                var resolvedPlanValidity = 0
                var resolvedPlanGrace = 0
                var planKnown = false

                if let existingPlan = plansByKey[pKey] {
                    resolvedPlanType = existingPlan.type
                    resolvedPlanPrice = existingPlan.price
                    resolvedPlanCredits = existingPlan.credits
                    resolvedPlanDuration = existingPlan.durationDays
                    resolvedPlanValidity = existingPlan.validityDays
                    resolvedPlanGrace = existingPlan.graceDays
                    planKnown = true
                } else if let draftPlan = pendingNewPlans[pKey] {
                    resolvedPlanType = draftPlan.type
                    resolvedPlanPrice = draftPlan.price
                    resolvedPlanCredits = draftPlan.credits
                    resolvedPlanDuration = draftPlan.durationDays
                    resolvedPlanValidity = draftPlan.validityDays
                    resolvedPlanGrace = draftPlan.graceDays
                    planKnown = true
                }

                if !planKnown {
                    let typeRaw = raw(row, "planType") ?? ""
                    let normalizedType = normalizeText(typeRaw)
                    let parsedType: PlanType?
                    switch normalizedType {
                    case "", "a tempo", "atempo", "time", "tempo":
                        if typeRaw.isEmpty {
                            parsedType = (creditsRemainingRaw.isEmpty && creditsTotalRaw.isEmpty) ? .time : .credits
                        } else {
                            parsedType = .time
                        }
                    case "a ingressi", "aingressi", "credits", "ingressi", "crediti":
                        parsedType = .credits
                    default:
                        fail("tipo piano non valido: \"\(typeRaw)\" (usare A ingressi/A tempo).")
                        parsedType = nil
                    }
                    let chosenType = parsedType ?? .time
                    let tempStart = startDate ?? atStart
                    let duration: Int
                    if chosenType == .time, let endDate {
                        duration = max(1, tempStart.startOfDay.daysBetween(endDate.startOfDay))
                    } else if chosenType == .time {
                        duration = 30
                    } else {
                        duration = 0
                    }
                    let draft = NewPlanDraft(
                        key: pKey,
                        name: activePlanRaw.trimmed,
                        type: chosenType,
                        price: priceParsed ?? 0.0,
                        credits: chosenType == .credits ? (creditsTotalParsed ?? creditsRemainingParsed ?? 0) : 0,
                        durationDays: duration,
                        validityDays: 0,
                        graceDays: 0,
                        createdAt: at
                    )
                    localNewPlan = draft
                    resolvedPlanType = draft.type
                    resolvedPlanPrice = draft.price
                    resolvedPlanCredits = draft.credits
                    resolvedPlanDuration = draft.durationDays
                    resolvedPlanValidity = draft.validityDays
                    resolvedPlanGrace = draft.graceDays
                }

                let candidates = existingMemberships.filter { membership in
                    membership.member?.id == memberID && planNameKey(membership) == pKey
                }
                let matchedMembership: Membership?
                if let startDate {
                    matchedMembership = candidates.first { $0.startDate.startOfDay == startDate.startOfDay }
                } else {
                    matchedMembership = candidates.max { $0.startDate < $1.startDate }
                }
                let resolvedStart = startDate ?? matchedMembership?.startDate ?? atStart
                let resolvedEnd: Date?
                if let endDate {
                    resolvedEnd = endDate
                } else if let matchedMembership {
                    resolvedEnd = matchedMembership.endDate
                } else if resolvedPlanType == .time {
                    resolvedEnd = Calendar.current.date(byAdding: .day, value: max(resolvedPlanDuration, 1), to: resolvedStart)
                } else if resolvedPlanType == .credits && resolvedPlanValidity > 0 {
                    resolvedEnd = Calendar.current.date(byAdding: .day, value: resolvedPlanValidity, to: resolvedStart)
                } else {
                    resolvedEnd = nil
                }
                let creditsRemaining: Int
                if resolvedPlanType == .credits {
                    creditsRemaining = creditsRemainingParsed ?? matchedMembership?.creditsRemaining ?? resolvedPlanCredits
                } else {
                    creditsRemaining = 0
                }
                let pricePaid = priceParsed ?? matchedMembership?.pricePaid ?? resolvedPlanPrice
                let statusKey = normalizeText(raw(row, "membershipStatus") ?? "")
                let suspended: Bool
                if statusKey.isEmpty {
                    suspended = matchedMembership?.isSuspended ?? false
                } else {
                    suspended = ["sospeso", "sospesa", "suspended"].contains(statusKey)
                }
                let cancelled: Bool
                if statusKey.isEmpty {
                    cancelled = matchedMembership?.isCancelled ?? false
                } else {
                    cancelled = ["annullato", "annullata", "cancelled"].contains(statusKey)
                }
                if let matchedMembership {
                    updatedMembershipLocal = MembershipDraft(
                        existing: matchedMembership,
                        memberID: memberID,
                        planKey: pKey,
                        startDate: resolvedStart,
                        endDate: resolvedEnd,
                        creditsRemaining: creditsRemaining,
                        pricePaid: pricePaid,
                        isSuspended: suspended,
                        isCancelled: cancelled,
                        graceDays: matchedMembership.graceDays,
                        createdAt: matchedMembership.createdAt
                    )
                } else {
                    newMembershipLocal = MembershipDraft(
                        existing: nil,
                        memberID: memberID,
                        planKey: pKey,
                        startDate: resolvedStart,
                        endDate: resolvedEnd,
                        creditsRemaining: creditsRemaining,
                        pricePaid: pricePaid,
                        isSuspended: suspended,
                        isCancelled: cancelled,
                        graceDays: resolvedPlanGrace,
                        createdAt: at
                    )
                }
            }

            if errors.count > errorCountBefore { continue }

            let draft = MemberDraft(
                id: memberID,
                firstName: firstName,
                lastName: lastName,
                phone: phone,
                email: email,
                birthDate: birthDate,
                taxCode: taxCode,
                cardCode: cardCode,
                isActive: isActive,
                allowedLocationIDs: allowedLocationIDs,
                gdprConsent: gdpr,
                marketingConsent: marketing,
                notes: notes,
                createdAt: createdAt
            )

            if let existing {
                matchedExistingIDs.insert(existing.id)
                let oldCardKey = existing.cardCode.trimmed.uppercased()
                if !oldCardKey.isEmpty && oldCardKey != cardKey {
                    existingCards.removeValue(forKey: oldCardKey)
                }
                existingCards[cardKey] = existing
                updatedMemberDrafts.append(MemberUpdate(member: existing, draft: draft))
            } else {
                newMemberDrafts.append(draft)
                if !rowTax.isEmpty { fileTaxCodes[rowTax] = rowNumber }
                if !rowEmail.isEmpty { fileEmails[rowEmail] = rowNumber }
            }
            usedCardsInFile.insert(cardKey)

            if let localNewPlan {
                pendingNewPlans[localNewPlan.key] = localNewPlan
            }
            if let newMembershipLocal {
                newMembershipDrafts.append(newMembershipLocal)
            }
            if let updatedMembershipLocal {
                updatedMembershipDrafts.append(updatedMembershipLocal)
            }
        }

        if !errors.isEmpty {
            throw MemberImportError(errors: errors)
        }

        let result = MemberImportResult(
            createdMembers: newMemberDrafts.count,
            updatedMembers: updatedMemberDrafts.count,
            createdMemberships: newMembershipDrafts.count,
            updatedMemberships: updatedMembershipDrafts.count,
            createdPlans: pendingNewPlans.count
        )

        do {
            var insertedPlans: [String: MembershipPlan] = [:]
            for (key, draft) in pendingNewPlans {
                let plan = MembershipPlan(
                    name: draft.name,
                    type: draft.type,
                    price: draft.price,
                    credits: draft.credits,
                    durationDays: draft.durationDays,
                    validityDays: draft.validityDays,
                    graceDays: draft.graceDays,
                    maxFreezes: 1,
                    createdAt: draft.createdAt
                )
                context.insert(plan)
                insertedPlans[key] = plan
            }

            var insertedMembers: [UUID: Member] = [:]
            for draft in newMemberDrafts {
                let member = Member(
                    id: draft.id,
                    firstName: draft.firstName,
                    lastName: draft.lastName,
                    phone: draft.phone,
                    email: draft.email,
                    birthDate: draft.birthDate,
                    taxCode: draft.taxCode,
                    cardCode: draft.cardCode,
                    isActive: draft.isActive,
                    allowedLocationIDs: draft.allowedLocationIDs,
                    gdprConsent: draft.gdprConsent,
                    marketingConsent: draft.marketingConsent,
                    notes: draft.notes,
                    createdAt: draft.createdAt
                )
                context.insert(member)
                insertedMembers[draft.id] = member
            }

            for update in updatedMemberDrafts {
                let member = update.member
                let draft = update.draft
                member.firstName = draft.firstName
                member.lastName = draft.lastName
                member.phone = draft.phone
                member.email = draft.email
                member.birthDate = draft.birthDate
                member.taxCode = draft.taxCode
                member.cardCode = draft.cardCode
                member.isActive = draft.isActive
                member.allowedLocationIDs = draft.allowedLocationIDs
                member.gdprConsent = draft.gdprConsent
                member.marketingConsent = draft.marketingConsent
                member.notes = draft.notes
                member.createdAt = draft.createdAt
            }

            for draft in updatedMembershipDrafts {
                guard let membership = draft.existing else { continue }
                guard let plan = plansByKey[draft.planKey] ?? insertedPlans[draft.planKey] else { continue }
                membership.plan = plan
                membership.startDate = draft.startDate
                membership.endDate = draft.endDate
                membership.creditsRemaining = draft.creditsRemaining
                membership.pricePaid = draft.pricePaid
                membership.isSuspended = draft.isSuspended
                membership.isCancelled = draft.isCancelled
            }

            let existingByID = Dictionary(uniqueKeysWithValues: existingMembers.map { ($0.id, $0) })
            for draft in newMembershipDrafts {
                guard let member = existingByID[draft.memberID] ?? insertedMembers[draft.memberID] else { continue }
                guard let plan = plansByKey[draft.planKey] ?? insertedPlans[draft.planKey] else { continue }
                let membership = Membership(
                    member: member,
                    plan: plan,
                    startDate: draft.startDate,
                    endDate: draft.endDate,
                    creditsRemaining: draft.creditsRemaining,
                    pricePaid: draft.pricePaid,
                    purchasedAtLocationID: nil,
                    isSuspended: draft.isSuspended,
                    suspendedAt: nil,
                    freezeCount: 0,
                    isCancelled: draft.isCancelled,
                    graceDays: draft.graceDays,
                    notes: "",
                    createdAt: draft.createdAt
                )
                context.insert(membership)
            }

            try context.save()
        } catch {
            context.rollback()
            throw error
        }

        AuditService.log("Importazione Excel", details: result.summary, actor: actor, context: context)
        return result
    }

    // MARK: - Helpers

    private static let headerFields: [String: String] = [
        "nome": "firstName",
        "cognome": "lastName",
        "telefono": "phone",
        "email": "email",
        "datadinascita": "birthDate",
        "codicefiscale": "taxCode",
        "codicetessera": "cardCode",
        "statoiscritto": "active",
        "attivo": "active",
        "sediabilitate": "locations",
        "sedi": "locations",
        "consensoprivacy": "gdpr",
        "consensogdpr": "gdpr",
        "gdpr": "gdpr",
        "consensomarketing": "marketing",
        "marketing": "marketing",
        "dataiscrizione": "createdAt",
        "note": "notes",
        "abbonamentoattivo": "activePlan",
        "statoabbonamento": "membershipStatus",
        "tipopiano": "planType",
        "creditiresidui": "creditsRemaining",
        "creditiinclusi": "creditsIncluded",
        "inizioabbonamentoattivo": "membershipStart",
        "scadenzaabbonamentoattivo": "membershipEnd",
        "prezzoabbonamentoattivo": "membershipPrice"
    ]

    private static func activeMembership(of member: Member, at: Date) -> Membership? {
        member.memberships
            .filter { isUsable($0, at: at) }
            .sorted { ($0.endDate ?? .distantFuture) < ($1.endDate ?? .distantFuture) }
            .first
    }

    private static func isUsable(_ membership: Membership, at: Date) -> Bool {
        let current = status(of: membership, at: at)
        return current == .active || current == .expiring
    }

    private static func status(of membership: Membership, at: Date) -> MembershipStatus {
        if membership.isCancelled { return .cancelled }
        if membership.isSuspended { return .suspended }
        if let endDate = membership.endDate {
            let graceEnd = Calendar.current.date(byAdding: .day, value: membership.graceDays, to: endDate) ?? endDate
            if graceEnd < at { return .expired }
        }
        if membership.plan?.type == .credits && membership.creditsRemaining <= 0 {
            return .exhausted
        }
        if let remaining = daysRemaining(membership, at: at), remaining <= 7 {
            return .expiring
        }
        return .active
    }

    private static func daysRemaining(_ membership: Membership, at: Date) -> Int? {
        guard let endDate = membership.endDate else { return nil }
        return Calendar.current.dateComponents([.day], from: at.startOfDay, to: endDate.startOfDay).day
    }

    private static func planNameKey(_ membership: Membership) -> String {
        planKey(membership.plan?.name ?? "")
    }

    private static func planKey(_ name: String) -> String {
        normalizeText(name)
    }

    private static func normalizeText(_ value: String) -> String {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        let folded = trimmed.folding(
            options: [.diacriticInsensitive, .caseInsensitive],
            locale: Locale(identifier: "it_IT")
        )
        let collapsed = folded.split(whereSeparator: { $0.isWhitespace }).joined(separator: " ")
        return collapsed.lowercased()
    }

    private static func headerKey(_ value: String) -> String {
        let normalized = normalizeText(value)
        var out = ""
        for scalar in normalized.unicodeScalars where CharacterSet.alphanumerics.contains(scalar) {
            out.unicodeScalars.append(scalar)
        }
        return out
    }

    private static func parseBool(_ value: String) -> Bool? {
        switch normalizeText(value) {
        case "si", "s", "yes", "true", "1", "attivo", "attiva", "vero":
            return true
        case "no", "n", "false", "0", "sospeso", "sospesa", "disattivo", "disattiva", "falso":
            return false
        default:
            return nil
        }
    }

    private static func parseAmount(_ value: String) -> Double? {
        var cleaned = value.trimmed
            .replacingOccurrences(of: "€", with: "")
            .replacingOccurrences(of: " ", with: "")
        if cleaned.contains(",") {
            cleaned = cleaned.replacingOccurrences(of: ".", with: "")
            cleaned = cleaned.replacingOccurrences(of: ",", with: ".")
        }
        return Double(cleaned)
    }

    private static let dateFormats: [(pattern: String, format: String)] = [
        ("^\\d{4}-\\d{2}-\\d{2}$", "yyyy-MM-dd"),
        ("^\\d{1,2}/\\d{1,2}/\\d{4}$", "d/M/yyyy"),
        ("^\\d{1,2}-\\d{1,2}-\\d{4}$", "d-M-yyyy"),
        ("^\\d{1,2}/\\d{1,2}/\\d{2}$", "d/M/yy")
    ]

    private static func parseDate(_ value: String) -> Date? {
        var text = value.trimmed
        if text.isEmpty { return nil }
        if let separator = text.firstIndex(where: { $0 == " " || $0 == "T" }) {
            text = String(text[..<separator])
        }
        text = text.trimmed
        for item in dateFormats {
            if text.range(of: item.pattern, options: .regularExpression) != nil {
                let formatter = DateFormatter()
                formatter.locale = Locale(identifier: "en_US_POSIX")
                formatter.calendar = Calendar(identifier: .gregorian)
                formatter.timeZone = .current
                formatter.dateFormat = item.format
                formatter.isLenient = false
                if let date = formatter.date(from: text) {
                    return date
                }
                return nil
            }
        }
        // Data seriale di Excel (es. 45123)
        let serialText = value.trimmed.replacingOccurrences(of: ",", with: ".")
        if let serial = Double(serialText), serial > 0, serial < 2_958_466 {
            var calendar = Calendar(identifier: .gregorian)
            calendar.timeZone = .current
            if let base = calendar.date(from: DateComponents(year: 1899, month: 12, day: 30)) {
                return calendar.date(byAdding: .day, value: Int(serial), to: base)
            }
        }
        return nil
    }

    private static func generateCardCode(used: Set<String>) -> String {
        let upper = Set(used.map { $0.uppercased() })
        var code = ""
        var attempts = 0
        repeat {
            code = "T-\(Int.random(in: 100000...999999))"
            attempts += 1
        } while upper.contains(code) && attempts < 5000
        return code
    }
}

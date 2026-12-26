import SwiftUI
import SwiftData

/// Schede KPI della dashboard che aprono un elenco di dettaglio.
enum DashboardDetailKind: String, Hashable, Identifiable {
    case todayPayments
    case todayCheckIns
    case activeMemberships
    case expiringMemberships
    case sevenDayPayments

    var id: String { rawValue }

    var title: String {
        switch self {
        case .todayPayments: return "Incasso oggi"
        case .todayCheckIns: return "Ingressi oggi"
        case .activeMemberships: return "Abbonamenti attivi"
        case .expiringMemberships: return "In scadenza"
        case .sevenDayPayments: return "Incassi ultimi 7 giorni"
        }
    }

    var icon: String {
        switch self {
        case .todayPayments, .sevenDayPayments: return "eurosign.circle"
        case .todayCheckIns: return "checkmark.circle"
        case .activeMemberships: return "person.2"
        case .expiringMemberships: return "clock.badge.exclamationmark"
        }
    }

    var tint: Color {
        switch self {
        case .todayPayments, .sevenDayPayments: return AppTheme.success
        case .todayCheckIns: return AppTheme.info
        case .activeMemberships: return AppTheme.brand
        case .expiringMemberships: return AppTheme.warning
        }
    }
}

/// Elenco di dettaglio aperto da una scheda KPI della dashboard.
/// Applica gli stessi filtri della dashboard (sede selezionata, data odierna, soglia avvisi)
/// e permette di aprire la scheda dell'iscritto collegato.
struct DashboardDetailView: View {
    let kind: DashboardDetailKind

    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var checkIns: [CheckIn]
    @Query private var payments: [Payment]
    @Query private var memberships: [Membership]

    private var selectedLocationID: UUID? { app.selectedLocationID }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                summaryCard
                content
            }
            .padding(16)
        }
        .background(AppTheme.background)
        .navigationTitle(kind.title)
        .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: - Riepilogo

    private var summaryValue: String {
        switch kind {
        case .todayPayments: return todayPayments.reduce(0) { $0 + $1.amount }.euro
        case .todayCheckIns: return "\(todayCheckIns.count)"
        case .activeMemberships: return "\(activeMemberships.count)"
        case .expiringMemberships: return "\(expiringMemberships.count)"
        case .sevenDayPayments: return sevenDayPayments.reduce(0) { $0 + $1.amount }.euro
        }
    }

    private var summarySubtitle: String {
        switch kind {
        case .todayPayments: return "\(todayPayments.count) pagamenti registrati oggi"
        case .todayCheckIns: return "Registrati in reception"
        case .activeMemberships: return "Abbonamenti utilizzabili"
        case .expiringMemberships: return "Entro \(app.leadDays) giorni"
        case .sevenDayPayments: return "\(sevenDayPayments.count) pagamenti negli ultimi 7 giorni"
        }
    }

    private var emptyTitle: String {
        switch kind {
        case .todayPayments: return "Nessun incasso oggi"
        case .todayCheckIns: return "Nessun ingresso oggi"
        case .activeMemberships: return "Nessun abbonamento attivo"
        case .expiringMemberships: return "Nessun abbonamento in scadenza"
        case .sevenDayPayments: return "Nessun incasso negli ultimi 7 giorni"
        }
    }

    private var emptyMessage: String {
        switch kind {
        case .todayPayments: return "I pagamenti registrati oggi compariranno qui."
        case .todayCheckIns: return "Gli ingressi registrati in reception compariranno qui con orario, tipo, sede e operatore."
        case .activeMemberships: return "Gli abbonamenti attivi compariranno qui con iscritto, piano e scadenza."
        case .expiringMemberships: return "Nessun abbonamento scade entro \(app.leadDays) giorni."
        case .sevenDayPayments: return "I pagamenti degli ultimi 7 giorni compariranno qui."
        }
    }

    private var summaryCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(summaryValue)
                        .font(.system(size: 25, weight: .bold, design: .rounded))
                    Spacer()
                    Image(systemName: kind.icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(kind.tint)
                        .frame(width: 34, height: 34)
                        .background(kind.tint.opacity(0.12))
                        .clipShape(Circle())
                }
                Text(summarySubtitle)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(kind.tint)
                Text("Sede: \(selectedLocationName)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: - Contenuto

    @ViewBuilder
    private var content: some View {
        switch kind {
        case .todayPayments:
            paymentList(todayPayments)
        case .sevenDayPayments:
            paymentList(sevenDayPayments)
        case .todayCheckIns:
            if todayCheckIns.isEmpty {
                emptyCard
            } else {
                ForEach(todayCheckIns) { checkIn in
                    CheckInDetailRow(checkIn: checkIn, data: data)
                }
            }
        case .activeMemberships:
            if activeMemberships.isEmpty {
                emptyCard
            } else {
                ForEach(activeMemberships) { membership in
                    MembershipDetailRow(membership: membership, data: data)
                }
            }
        case .expiringMemberships:
            if expiringMemberships.isEmpty {
                emptyCard
            } else {
                ForEach(expiringMemberships) { membership in
                    MembershipDetailRow(membership: membership, data: data)
                }
            }
        }
    }

    @ViewBuilder
    private func paymentList(_ items: [Payment]) -> some View {
        if items.isEmpty {
            emptyCard
        } else {
            ForEach(items) { payment in
                PaymentDetailRow(payment: payment, data: data)
            }
        }
    }

    private var emptyCard: some View {
        AppCard {
            EmptyStateView(icon: kind.icon, title: emptyTitle, message: emptyMessage)
        }
    }

    // MARK: - Dati

    private var todayPayments: [Payment] {
        let calendar = Calendar.current
        return payments
            .filter { payment in
                calendar.isDateInToday(payment.date) && matches(locationID: payment.locationID)
            }
            .sorted { $0.date > $1.date }
    }

    private var todayCheckIns: [CheckIn] {
        CheckInService.checkInsToday(checkIns, locationID: selectedLocationID)
            .sorted { $0.date > $1.date }
    }

    private var activeMemberships: [Membership] {
        memberships
            .filter { membership in
                guard membership.isUsable else { return false }
                if let selectedLocationID {
                    return membership.isValid(for: selectedLocationID)
                }
                return true
            }
            .sorted { ($0.endDate ?? .distantFuture) < ($1.endDate ?? .distantFuture) }
    }

    private var expiringMemberships: [Membership] {
        SubscriptionService.expiring(
            memberships: memberships,
            withinDays: app.leadDays,
            locationID: selectedLocationID
        )
    }

    private var sevenDayPayments: [Payment] {
        let calendar = Calendar.current
        let startOfToday = calendar.startOfDay(for: .now)
        let from = calendar.date(byAdding: .day, value: -6, to: startOfToday) ?? startOfToday
        let to = calendar.date(byAdding: .day, value: 1, to: startOfToday) ?? .now
        return ReportingService.filtered(payments, from: from, to: to, locationID: selectedLocationID)
            .sorted { $0.date > $1.date }
    }

    private func matches(locationID: UUID?) -> Bool {
        guard let selectedLocationID else { return true }
        return locationID == selectedLocationID
    }

    private var selectedLocationName: String {
        guard let selectedLocationID else { return "Tutte le sedi" }
        return data.locationName(selectedLocationID)
    }

    private var data: DashboardDetailData {
        DashboardDetailData(locations: locations, selectedLocationID: selectedLocationID)
    }
}

/// Piccolo helper per mostrare i nomi delle sedi nelle righe di dettaglio.
private struct DashboardDetailData {
    let locations: [Location]
    let selectedLocationID: UUID?

    func locationName(_ id: UUID?) -> String {
        guard let id else { return "Sede" }
        return locations.first(where: { $0.id == id })?.name ?? "Sede"
    }

    func locationScope(for plan: MembershipPlan?) -> String {
        if let selectedLocationID {
            return locationName(selectedLocationID)
        }
        guard let plan, !plan.allowedLocationIDs.isEmpty else { return "Tutte le sedi" }
        return plan.allowedLocationIDs.map { locationName($0) }.joined(separator: ", ")
    }
}

/// Card che apre la scheda dell'iscritto solo se la riga e collegata a un iscritto.
private struct MemberLinkCard<Content: View>: View {
    let member: Member?
    let content: Content

    init(member: Member?, @ViewBuilder content: () -> Content) {
        self.member = member
        self.content = content()
    }

    var body: some View {
        if let member {
            NavigationLink {
                MemberDetailView(member: member)
            } label: {
                AppCard(padding: 12) { content }
            }
            .buttonStyle(.plain)
        } else {
            AppCard(padding: 12) { content }
        }
    }
}

private struct RowIcon: View {
    let systemName: String
    let color: Color

    var body: some View {
        Image(systemName: systemName)
            .font(.system(size: 14, weight: .semibold))
            .foregroundStyle(color)
            .frame(width: 34, height: 34)
            .background(color.opacity(0.12))
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
    }
}

private struct MemberChevron: View {
    let member: Member?

    var body: some View {
        if member != nil {
            Image(systemName: "chevron.right")
                .font(.caption2.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
    }
}

private struct PaymentDetailRow: View {
    let payment: Payment
    let data: DashboardDetailData

    private var member: Member? { payment.member }

    private var displayName: String {
        if let member { return member.fullName }
        return payment.note.trimmed.isEmpty ? "Ospite" : payment.note
    }

    var body: some View {
        MemberLinkCard(member: member) {
            HStack(spacing: 10) {
                RowIcon(systemName: "creditcard", color: payment.method.tint)
                VStack(alignment: .leading, spacing: 2) {
                    Text(displayName)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                    Text("\(payment.kindDescription) · \(payment.method.title)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                    Text(detailLine)
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
                Spacer(minLength: 6)
                Text(payment.amount.euro)
                    .font(.subheadline.weight(.bold))
                MemberChevron(member: member)
            }
        }
    }

    private var detailLine: String {
        var parts = ["\(payment.date.shortDate) \(payment.date.shortTime) · \(data.locationName(payment.locationID))"]
        if !payment.receiptNumber.isEmpty {
            parts.append("Ricevuta \(payment.receiptNumber)")
        }
        return parts.joined(separator: " · ")
    }
}

private struct CheckInDetailRow: View {
    let checkIn: CheckIn
    let data: DashboardDetailData

    private var member: Member? { checkIn.member }

    private var detailLine: String {
        var parts = ["\(checkIn.date.shortTime) · \(checkIn.kind.title)"]
        if !checkIn.operatorName.trimmed.isEmpty {
            parts.append("Operatore \(checkIn.operatorName)")
        }
        parts.append(data.locationName(checkIn.locationID))
        return parts.joined(separator: " · ")
    }

    var body: some View {
        MemberLinkCard(member: member) {
            HStack(spacing: 10) {
                RowIcon(systemName: "checkmark.circle", color: checkIn.kind.tint)
                VStack(alignment: .leading, spacing: 2) {
                    Text(checkIn.displayName)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                    Text(detailLine)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                    if !checkIn.note.trimmed.isEmpty && member != nil {
                        Text(checkIn.note)
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                }
                Spacer(minLength: 6)
                if checkIn.amountPaid > 0 {
                    Text(checkIn.amountPaid.euro)
                        .font(.subheadline.weight(.bold))
                }
                MemberChevron(member: member)
            }
        }
    }
}

private struct MembershipDetailRow: View {
    let membership: Membership
    let data: DashboardDetailData

    private var member: Member? { membership.member }

    var body: some View {
        MemberLinkCard(member: member) {
            HStack(spacing: 10) {
                AvatarView(initials: member?.initials ?? "?", size: 38)
                VStack(alignment: .leading, spacing: 2) {
                    Text(member?.fullName ?? "Iscritto")
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                    Text("\(membership.planName) · \(membership.creditsDescription)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                    Text("\(membership.expiryDescription) · \(data.locationScope(for: membership.plan))")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
                Spacer(minLength: 4)
                StatusBadge(text: membership.status.title, color: membership.status.color)
                MemberChevron(member: member)
            }
        }
    }
}

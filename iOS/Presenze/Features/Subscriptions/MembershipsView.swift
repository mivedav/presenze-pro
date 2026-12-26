import SwiftUI
import SwiftData

struct RenewTarget: Identifiable {
    let id = UUID()
    let member: Member
    let plan: MembershipPlan?
}

enum MembershipFilter: String, CaseIterable, Identifiable {
    case all
    case active
    case expiring
    case expired
    case suspended

    var id: String { rawValue }

    var title: String {
        switch self {
        case .all: return "Tutte"
        case .active: return "Attive"
        case .expiring: return "In scadenza"
        case .expired: return "Scadute o esaurite"
        case .suspended: return "Sospese"
        }
    }
}

struct MembershipsView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query private var memberships: [Membership]

    @State private var filter: MembershipFilter = .all
    @State private var renewTarget: RenewTarget?
    @State private var cancelTarget: Membership?

    private var filtered: [Membership] {
        memberships
            .filter { membership in
                switch filter {
                case .all:
                    return true
                case .active:
                    return membership.status == .active || membership.status == .expiring
                case .expiring:
                    return membership.status == .expiring
                case .expired:
                    return membership.status == .expired || membership.status == .exhausted
                case .suspended:
                    return membership.status == .suspended
                }
            }
            .sorted { lhs, rhs in
                let leftPriority = sortPriority(lhs.status)
                let rightPriority = sortPriority(rhs.status)
                if leftPriority != rightPriority { return leftPriority < rightPriority }
                return (lhs.endDate ?? .distantFuture) < (rhs.endDate ?? .distantFuture)
            }
    }

    var body: some View {
        VStack(spacing: 12) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(MembershipFilter.allCases) { item in
                        FilterChip(title: item.title, isSelected: filter == item) {
                            filter = item
                        }
                    }
                }
                .padding(.horizontal, 16)
            }

            if filtered.isEmpty {
                Spacer()
                EmptyStateView(
                    icon: "creditcard",
                    title: "Nessun abbonamento",
                    message: "Non ci sono abbonamenti in questa categoria."
                )
                Spacer()
            } else {
                List {
                    ForEach(filtered) { membership in
                        row(membership)
                            .listRowBackground(AppTheme.card)
                    }
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
            }
        }
        .padding(.top, 8)
        .background(AppTheme.background)
        .navigationTitle("Abbonamenti")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $renewTarget) { target in
            SellMembershipView(preselectedMember: target.member, preselectedPlan: target.plan)
                .environmentObject(app)
        }
        .confirmationDialog(
            "Annullare l'abbonamento?",
            isPresented: Binding(
                get: { cancelTarget != nil },
                set: { if !$0 { cancelTarget = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Annulla abbonamento", role: .destructive) {
                if let cancelTarget {
                    SubscriptionService.cancel(cancelTarget, context: context)
                    app.showToast("Abbonamento annullato")
                }
                cancelTarget = nil
            }
            Button("Indietro", role: .cancel) {
                cancelTarget = nil
            }
        } message: {
            Text("L'abbonamento verrà disattivato ma resterà nello storico dell'iscritto.")
        }
    }

    @ViewBuilder
    private func row(_ membership: Membership) -> some View {
        if let member = membership.member {
            HStack(spacing: 0) {
                NavigationLink {
                    MemberDetailView(member: member)
                } label: {
                    rowContent(membership)
                }
                actionsMenu(membership)
            }
        } else {
            HStack(spacing: 0) {
                rowContent(membership)
                Spacer(minLength: 4)
                actionsMenu(membership)
            }
        }
    }

    private func rowContent(_ membership: Membership) -> some View {
        HStack(spacing: 12) {
            AvatarView(
                initials: membership.member?.initials ?? "?",
                color: AppTheme.color(hex: membership.plan?.colorHex ?? "#0E7C6B"),
                size: 40
            )
            VStack(alignment: .leading, spacing: 3) {
                Text(membership.member?.fullName ?? "Iscritto non disponibile")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Text("\(membership.planName) · \(membership.creditsDescription)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                Text(membership.expiryDescription)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(membership.status.color)
            }
            Spacer(minLength: 4)
            StatusBadge(text: membership.status.title, color: membership.status.color)
        }
        .padding(.vertical, 4)
    }

    @ViewBuilder
    private func actionsMenu(_ membership: Membership) -> some View {
        Menu {
            if let member = membership.member {
                Button {
                    renewTarget = RenewTarget(member: member, plan: membership.plan)
                } label: {
                    Label("Rinnova", systemImage: "arrow.triangle.2.circlepath")
                }
            }
            if membership.isSuspended {
                Button {
                    SubscriptionService.unfreeze(membership, context: context)
                    app.showToast("Abbonamento riattivato")
                } label: {
                    Label("Riattiva", systemImage: "play.circle")
                }
            } else if membership.canFreeze() && (membership.status == .active || membership.status == .expiring) {
                Button {
                    SubscriptionService.freeze(membership, context: context)
                    app.showToast("Abbonamento sospeso")
                } label: {
                    Label("Sospendi", systemImage: "pause.circle")
                }
            }
            if membership.status == .active || membership.status == .expiring || membership.status == .suspended {
                Button(role: .destructive) {
                    cancelTarget = membership
                } label: {
                    Label("Annulla abbonamento", systemImage: "xmark.circle")
                }
            }
        } label: {
            Image(systemName: "ellipsis.circle")
                .font(.title3)
                .foregroundStyle(.secondary)
                .padding(.leading, 8)
                .padding(.vertical, 6)
        }
    }

    private func sortPriority(_ status: MembershipStatus) -> Int {
        switch status {
        case .expiring: return 0
        case .active: return 1
        case .suspended: return 2
        case .expired: return 3
        case .exhausted: return 4
        case .cancelled: return 5
        }
    }
}

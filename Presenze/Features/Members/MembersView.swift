import SwiftUI
import SwiftData

struct MembersView: View {
    @Query(sort: \Member.lastName) private var members: [Member]
    @State private var search = ""
    @State private var filter: MemberFilter = .all
    @State private var showNewMember = false

    private var filtered: [Member] {
        let query = search.trimmed.lowercased()
        return members.filter { member in
            let matchesFilter: Bool
            switch filter {
            case .all:
                matchesFilter = true
            case .active:
                matchesFilter = member.isActive
            case .expiring:
                matchesFilter = member.activeMembership?.status == .expiring
            case .withoutMembership:
                matchesFilter = !member.hasActiveMembership
            }
            guard matchesFilter else { return false }
            guard !query.isEmpty else { return true }
            return member.fullName.lowercased().contains(query)
                || member.phone.lowercased().contains(query)
                || member.cardCode.lowercased().contains(query)
                || member.email.lowercased().contains(query)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                SearchField(text: $search, placeholder: "Cerca iscritto")
                    .padding(.horizontal, 16)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(MemberFilter.allCases) { item in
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
                        icon: "person.2",
                        title: "Nessun iscritto",
                        message: search.isEmpty
                            ? "Aggiungi il primo iscritto con il pulsante +."
                            : "Nessun risultato per la ricerca."
                    )
                    Spacer()
                } else {
                    List {
                        ForEach(filtered) { member in
                            NavigationLink {
                                MemberDetailView(member: member)
                            } label: {
                                MemberRow(member: member)
                            }
                            .listRowBackground(AppTheme.card)
                        }
                    }
                    .listStyle(.plain)
                    .scrollContentBackground(.hidden)
                }
            }
            .padding(.top, 8)
            .background(AppTheme.background)
            .navigationTitle("Iscritti")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showNewMember = true
                    } label: {
                        Image(systemName: "plus")
                    }
                }
            }
            .sheet(isPresented: $showNewMember) {
                MemberFormView()
            }
        }
    }
}

enum MemberFilter: String, CaseIterable, Identifiable {
    case all
    case active
    case expiring
    case withoutMembership

    var id: String { rawValue }

    var title: String {
        switch self {
        case .all: return "Tutti"
        case .active: return "Attivi"
        case .expiring: return "In scadenza"
        case .withoutMembership: return "Senza abbonamento"
        }
    }
}

struct MemberRow: View {
    let member: Member

    var body: some View {
        HStack(spacing: 12) {
            AvatarView(
                initials: member.initials,
                color: AppTheme.color(hex: member.activeMembership?.plan?.colorHex ?? "#0E7C6B")
            )
            VStack(alignment: .leading, spacing: 3) {
                Text(member.fullName)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(member.isActive ? Color.primary : Color.secondary)
                Text(contactLine)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if let membership = member.activeMembership {
                    Text("\(membership.planName) · \(membership.expiryDescription)")
                        .font(.caption2)
                        .foregroundStyle(membership.status.color)
                        .lineLimit(1)
                } else {
                    Text("Nessun abbonamento attivo")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer(minLength: 4)
            if let membership = member.activeMembership {
                StatusBadge(text: membership.status.title, color: membership.status.color)
            } else {
                StatusBadge(text: member.isActive ? "Senza piano" : "Sospeso", color: .gray)
            }
        }
        .padding(.vertical, 4)
    }

    private var contactLine: String {
        if !member.phone.isEmpty { return member.phone }
        if !member.email.isEmpty { return member.email }
        return member.cardCode
    }
}

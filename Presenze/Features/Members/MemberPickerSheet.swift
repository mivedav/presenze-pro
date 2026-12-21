import SwiftUI
import SwiftData

struct MemberPickerSheet: View {
    var title: String = "Seleziona iscritto"
    var onSelect: (Member) -> Void

    @Environment(\.dismiss) private var dismiss
    @Query(sort: \Member.lastName) private var members: [Member]
    @State private var search = ""

    private var filtered: [Member] {
        let query = search.trimmed.lowercased()
        let active = members.filter(\.isActive)
        guard !query.isEmpty else { return active }
        return active.filter { member in
            member.fullName.lowercased().contains(query)
                || member.phone.lowercased().contains(query)
                || member.cardCode.lowercased().contains(query)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                SearchField(text: $search, placeholder: "Cerca iscritto")
                    .padding(.horizontal, 16)
                    .padding(.top, 8)

                if filtered.isEmpty {
                    EmptyStateView(
                        icon: "person.crop.circle.badge.questionmark",
                        title: "Nessun iscritto",
                        message: "Nessun risultato per la ricerca."
                    )
                    Spacer()
                } else {
                    List(filtered) { member in
                        Button {
                            onSelect(member)
                            dismiss()
                        } label: {
                            HStack(spacing: 12) {
                                AvatarView(
                                    initials: member.initials,
                                    color: AppTheme.color(hex: member.activeMembership?.plan?.colorHex ?? "#0E7C6B")
                                )
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(member.fullName)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(.primary)
                                    Text(member.phone.isEmpty ? member.cardCode : member.phone)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                            }
                        }
                        .buttonStyle(.plain)
                    }
                    .listStyle(.plain)
                }
            }
            .background(AppTheme.background)
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Chiudi") { dismiss() }
                }
            }
        }
    }
}

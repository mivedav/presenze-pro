import SwiftUI
import SwiftData

struct CheckInSheet: View {
    let member: Member
    let location: Location

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState

    @State private var errorMessage: String?
    @State private var showSellEntry = false
    @State private var showSellMembership = false

    private var validMembership: Membership? {
        member.membership(validFor: location.id)
    }

    private var fallbackMembership: Membership? {
        member.memberships
            .filter { $0.status != .cancelled }
            .sorted { ($0.endDate ?? .distantFuture) > ($1.endDate ?? .distantFuture) }
            .first
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    memberHeader
                    membershipCard
                    actionButtons
                }
                .padding(16)
            }
            .background(AppTheme.background)
            .navigationTitle("Check-in")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Chiudi") { dismiss() }
                }
            }
            .sheet(isPresented: $showSellEntry) {
                SellSingleEntryView(preselectedMember: member)
                    .environmentObject(app)
            }
            .sheet(isPresented: $showSellMembership) {
                SellMembershipView(preselectedMember: member)
                    .environmentObject(app)
            }
            .alert("Check-in non riuscito", isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) { errorMessage = nil }
            } message: {
                Text(errorMessage ?? "")
            }
        }
    }

    private var memberHeader: some View {
        AppCard {
            HStack(spacing: 14) {
                AvatarView(
                    initials: member.initials,
                    color: AppTheme.color(hex: validMembership?.plan?.colorHex ?? "#0E7C6B"),
                    size: 56
                )
                VStack(alignment: .leading, spacing: 3) {
                    Text(member.fullName)
                        .font(.title3.weight(.bold))
                    Text(member.phone.isEmpty ? member.cardCode : "\(member.phone) · \(member.cardCode)")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    HStack(spacing: 4) {
                        Image(systemName: "mappin.and.ellipse")
                            .font(.caption2)
                        Text(location.name)
                            .font(.caption.weight(.semibold))
                    }
                    .foregroundStyle(AppTheme.color(hex: location.colorHex))
                }
                Spacer(minLength: 0)
            }
        }
    }

    private var membershipCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label("Abbonamento", systemImage: "creditcard")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Spacer()
                    if let validMembership {
                        StatusBadge(text: validMembership.status.title, color: validMembership.status.color)
                    }
                }

                if let validMembership {
                    Text(validMembership.planName)
                        .font(.title3.weight(.bold))
                    InfoRow(icon: "ticket", title: "Residuo", value: validMembership.creditsDescription)
                    InfoRow(icon: "calendar", title: "Scadenza", value: validMembership.expiryDescription)
                } else if let fallbackMembership {
                    Text(fallbackMembership.planName)
                        .font(.title3.weight(.bold))
                    HStack(spacing: 8) {
                        StatusBadge(text: fallbackMembership.status.title, color: fallbackMembership.status.color)
                        StatusBadge(text: "Non valido qui", color: AppTheme.danger)
                    }
                    Text(fallbackDetails(fallbackMembership))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                } else {
                    Text("Nessun abbonamento")
                        .font(.title3.weight(.bold))
                    Text("Questo iscritto non ha abbonamenti registrati. Vendi un abbonamento o un ingresso singolo.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
    }

    private var actionButtons: some View {
        VStack(spacing: 10) {
            if validMembership != nil {
                Button {
                    performCheckIn()
                } label: {
                    Label("Registra ingresso", systemImage: "checkmark.circle.fill")
                }
                .buttonStyle(PrimaryButtonStyle())
            } else {
                Button {
                    showSellMembership = true
                } label: {
                    Label("Vendi abbonamento", systemImage: "creditcard")
                }
                .buttonStyle(PrimaryButtonStyle())
            }

            Button {
                showSellEntry = true
            } label: {
                Label("Vendi ingresso singolo", systemImage: "ticket")
            }
            .buttonStyle(SecondaryButtonStyle())

            if validMembership != nil {
                Button {
                    showSellMembership = true
                } label: {
                    Label("Vendi nuovo abbonamento", systemImage: "creditcard")
                }
                .buttonStyle(SecondaryButtonStyle())
            }

            NavigationLink {
                MemberDetailView(member: member)
            } label: {
                Label("Apri scheda iscritto", systemImage: "person.text.rectangle")
            }
            .buttonStyle(SecondaryButtonStyle())
        }
    }

    private func fallbackDetails(_ membership: Membership) -> String {
        if !membership.isValid(for: location.id) {
            return "Il piano \(membership.planName) non include la sede \(location.name)."
        }
        switch membership.status {
        case .expired:
            return "Abbonamento scaduto: \(membership.expiryDescription)."
        case .exhausted:
            return "Crediti esauriti: \(membership.creditsDescription)."
        case .suspended:
            return "Abbonamento sospeso. Riattivalo dalla scheda iscritto."
        case .cancelled:
            return "Abbonamento annullato."
        default:
            return membership.expiryDescription
        }
    }

    private func performCheckIn() {
        do {
            _ = try CheckInService.checkIn(
                member: member,
                location: location,
                membership: validMembership,
                blockDuplicates: app.blockDuplicateCheckIn,
                operatorName: app.operatorName,
                context: context
            )
            app.showToast("Ingresso registrato")
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

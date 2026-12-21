import SwiftUI
import SwiftData

struct CheckInView: View {
    @EnvironmentObject private var app: AppState
    @Query(sort: \Member.lastName) private var members: [Member]
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var checkIns: [CheckIn]

    @State private var search = ""
    @State private var selectedMember: Member?
    @State private var showScanner = false
    @State private var scanError: String?

    private var activeLocation: Location? {
        if let id = app.selectedLocationID,
           let location = locations.first(where: { $0.id == id && $0.isActive }) {
            return location
        }
        return locations.first(where: \.isActive) ?? locations.first
    }

    private var filteredMembers: [Member] {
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
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let location = activeLocation {
                        locationBanner(location)
                        SearchField(text: $search, placeholder: "Cerca per nome, telefono o tessera")
                        memberList(location: location)
                        todaySection(location: location)
                    } else {
                        EmptyStateView(
                            icon: "building.2",
                            title: "Nessuna sede attiva",
                            message: "Aggiungi una sede dalle impostazioni per iniziare a registrare gli ingressi."
                        )
                    }
                }
                .padding(16)
            }
            .background(AppTheme.background)
            .navigationTitle("Check-in")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button {
                        showScanner = true
                    } label: {
                        Image(systemName: "qrcode.viewfinder")
                    }
                    LocationPickerMenu()
                }
            }
            .sheet(item: $selectedMember) { member in
                if let location = activeLocation {
                    CheckInSheet(member: member, location: location)
                        .environmentObject(app)
                }
            }
            .sheet(isPresented: $showScanner) {
                QRScannerSheet { code in
                    handleScan(code)
                }
            }
            .alert("Tessera non riconosciuta", isPresented: Binding(
                get: { scanError != nil },
                set: { if !$0 { scanError = nil } }
            )) {
                Button("OK", role: .cancel) { scanError = nil }
            } message: {
                Text(scanError ?? "")
            }
        }
    }

    private func locationBanner(_ location: Location) -> some View {
        HStack(spacing: 10) {
            Circle()
                .fill(AppTheme.color(hex: location.colorHex))
                .frame(width: 10, height: 10)
            VStack(alignment: .leading, spacing: 1) {
                Text(location.name)
                    .font(.subheadline.weight(.semibold))
                Text(location.fullAddress.isEmpty ? location.openingHours : location.fullAddress)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 1) {
                Text("Ingresso singolo")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                Text(location.singleEntryPrice.euro)
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(AppTheme.brand)
            }
        }
        .padding(12)
        .background(AppTheme.card)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .strokeBorder(Color.primary.opacity(0.05), lineWidth: 1)
        )
    }

    private func memberList(location: Location) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Seleziona iscritto")
                    .font(.headline)
                Spacer()
                Text("\(filteredMembers.count)")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(.secondary)
            }

            if filteredMembers.isEmpty {
                AppCard {
                    EmptyStateView(
                        icon: "person.crop.circle.badge.questionmark",
                        title: "Nessun iscritto trovato",
                        message: "Prova con un altro nome, telefono o codice tessera."
                    )
                }
            } else {
                LazyVStack(spacing: 8) {
                    ForEach(filteredMembers) { member in
                        memberRow(member, location: location)
                    }
                }
            }
        }
    }

    private func memberRow(_ member: Member, location: Location) -> some View {
        Button {
            selectedMember = member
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
                    Text(member.activeMembership.map { "\($0.planName) · \($0.creditsDescription)" } ?? "Nessun abbonamento attivo")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
                Spacer()
                membershipBadge(for: member, location: location)
            }
            .padding(12)
            .background(AppTheme.card)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(Color.primary.opacity(0.05), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder
    private func membershipBadge(for member: Member, location: Location) -> some View {
        if let membership = member.membership(validFor: location.id) {
            let isTime = membership.plan?.type == .time
            StatusBadge(
                text: isTime ? "Attivo" : "\(membership.creditsRemaining) ingressi",
                color: membership.status.color
            )
        } else {
            StatusBadge(text: "Nessuno", color: .gray)
        }
    }

    private func todaySection(location: Location) -> some View {
        let todays = CheckInService.checkInsToday(checkIns, locationID: location.id)
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Ingressi di oggi")
                    .font(.headline)
                Spacer()
                Text("\(todays.count)")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(AppTheme.brand)
            }

            AppCard(padding: 12) {
                if todays.isEmpty {
                    Text("Nessun ingresso registrato oggi in questa sede.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    VStack(spacing: 10) {
                        ForEach(todays.prefix(20)) { checkIn in
                            HStack(spacing: 10) {
                                Text(checkIn.date.shortTime)
                                    .font(.caption.weight(.bold))
                                    .foregroundStyle(.secondary)
                                    .frame(width: 44, alignment: .leading)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(checkIn.displayName)
                                        .font(.subheadline.weight(.semibold))
                                    Text(checkIn.kind.title + (checkIn.amountPaid > 0 ? " · \(checkIn.amountPaid.euro)" : ""))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(checkIn.kind.tint)
                            }
                        }
                    }
                }
            }
        }
    }

    private func handleScan(_ code: String) {
        guard activeLocation != nil else {
            scanError = "Nessuna sede attiva."
            showScanner = false
            return
        }
        let normalized = code.trimmed.uppercased()
        if let member = members.first(where: { $0.cardCode.uppercased() == normalized && $0.isActive }) {
            showScanner = false
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                selectedMember = member
            }
        } else {
            showScanner = false
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                scanError = "Nessun iscritto attivo con tessera \(code)."
            }
        }
    }
}

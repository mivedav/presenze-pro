import SwiftUI
import SwiftData
import UIKit

struct MemberDetailView: View {
    let member: Member

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var showEdit = false
    @State private var showQR = false
    @State private var showSellMembership = false
    @State private var showSellEntry = false
    @State private var showDeleteConfirm = false
    @State private var membershipToCancel: Membership?
    @State private var shareURL: URL?
    @State private var errorMessage: String?

    private var activeMembership: Membership? {
        member.activeMembership
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                headerCard
                actionButtons
                infoCard
                membershipsSection
                checkInsSection
                paymentsSection
                bookingsSection
                deleteButton
            }
            .padding(16)
        }
        .background(AppTheme.background)
        .navigationTitle(member.fullName)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button {
                    showQR = true
                } label: {
                    Image(systemName: "qrcode")
                }
                Button {
                    showEdit = true
                } label: {
                    Image(systemName: "pencil")
                }
            }
        }
        .sheet(isPresented: $showEdit) {
            MemberFormView(member: member)
                .environmentObject(app)
        }
        .sheet(isPresented: $showQR) {
            MemberQRSheet(member: member)
        }
        .sheet(isPresented: $showSellMembership) {
            SellMembershipView(preselectedMember: member, preselectedPlan: activeMembership?.plan)
                .environmentObject(app)
        }
        .sheet(isPresented: $showSellEntry) {
            SellSingleEntryView(preselectedMember: member)
                .environmentObject(app)
        }
        .sheet(isPresented: Binding(
            get: { shareURL != nil },
            set: { if !$0 { shareURL = nil } }
        )) {
            if let shareURL {
                ActivityView(items: [shareURL])
            }
        }
        .confirmationDialog(
            "Annullare l'abbonamento?",
            isPresented: Binding(
                get: { membershipToCancel != nil },
                set: { if !$0 { membershipToCancel = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Annulla abbonamento", role: .destructive) {
                if let membershipToCancel {
                    SubscriptionService.cancel(membershipToCancel, context: context)
                    app.showToast("Abbonamento annullato")
                }
                membershipToCancel = nil
            }
            Button("Indietro", role: .cancel) {
                membershipToCancel = nil
            }
        } message: {
            Text("L'abbonamento verrà disattivato ma resterà nello storico dell'iscritto.")
        }
        .confirmationDialog(
            "Eliminare l'iscritto?",
            isPresented: $showDeleteConfirm,
            titleVisibility: .visible
        ) {
            Button("Elimina definitivamente", role: .destructive) {
                deleteMember()
            }
            Button("Annulla", role: .cancel) {}
        } message: {
            Text("Verranno eliminati anche abbonamenti, ingressi, pagamenti e prenotazioni di \(member.fullName).")
        }
        .alert("Operazione non riuscita", isPresented: Binding(
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
    }

    // MARK: - Header

    private var headerCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    AvatarView(
                        initials: member.initials,
                        color: AppTheme.color(hex: activeMembership?.plan?.colorHex ?? "#0E7C6B"),
                        size: 60
                    )
                    VStack(alignment: .leading, spacing: 4) {
                        Text(member.fullName)
                            .font(.title2.weight(.bold))
                        Text(member.cardCode)
                            .font(.system(.caption, design: .monospaced))
                            .foregroundStyle(.secondary)
                        HStack(spacing: 6) {
                            StatusBadge(
                                text: member.isActive ? "Attivo" : "Sospeso",
                                color: member.isActive ? AppTheme.success : .gray
                            )
                            if let activeMembership {
                                StatusBadge(text: activeMembership.status.title, color: activeMembership.status.color)
                            }
                        }
                    }
                    Spacer(minLength: 0)
                }

                Divider()

                if let activeMembership {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(activeMembership.planName)
                                .font(.subheadline.weight(.semibold))
                            Text(activeMembership.creditsDescription)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 2) {
                            Text(activeMembership.expiryDescription)
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(activeMembership.status.color)
                            Text("Dal \(activeMembership.startDate.shortDate)")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                        }
                    }
                } else {
                    Text("Nessun abbonamento attivo. Registra un nuovo abbonamento o un ingresso singolo.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
    }

    private var actionButtons: some View {
        VStack(spacing: 10) {
            if activeMembership != nil {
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

            HStack(spacing: 10) {
                Button {
                    showSellMembership = true
                } label: {
                    Label(activeMembership == nil ? "Altro piano" : "Rinnova", systemImage: "arrow.triangle.2.circlepath")
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
                .buttonStyle(SecondaryButtonStyle())

                Button {
                    showSellEntry = true
                } label: {
                    Label("Ingresso singolo", systemImage: "ticket")
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
                .buttonStyle(SecondaryButtonStyle())
            }
        }
    }

    // MARK: - Info

    private var infoCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                Text("Informazioni")
                    .font(.headline)
                if !member.phone.isEmpty {
                    InfoRow(icon: "phone", title: "Telefono", value: member.phone)
                }
                if !member.email.isEmpty {
                    InfoRow(icon: "envelope", title: "Email", value: member.email)
                }
                if let birthDate = member.birthDate {
                    InfoRow(icon: "birthday.cake", title: "Nascita", value: birthDate.shortDate)
                }
                if !member.taxCode.isEmpty {
                    InfoRow(icon: "doc.text", title: "Codice fiscale", value: member.taxCode)
                }
                InfoRow(icon: "building.2", title: "Sedi abilitate", value: allowedLocationsText)
                InfoRow(
                    icon: "hand.raised",
                    title: "Consenso GDPR",
                    value: member.gdprConsent ? "Sì" : "No"
                )
                InfoRow(
                    icon: "megaphone",
                    title: "Marketing",
                    value: member.marketingConsent ? "Sì" : "No"
                )
                if !member.notes.isEmpty {
                    Divider()
                    Text("Note")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Text(member.notes)
                        .font(.subheadline)
                }
            }
        }
    }

    private var allowedLocationsText: String {
        guard !member.allowedLocationIDs.isEmpty else { return "Tutte le sedi" }
        let names = locations
            .filter { member.allowedLocationIDs.contains($0.id) }
            .map(\.name)
        return names.isEmpty ? "Tutte le sedi" : names.joined(separator: ", ")
    }

    // MARK: - Memberships

    private var membershipsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Abbonamenti")
                .font(.headline)
            if member.memberships.isEmpty {
                AppCard(padding: 14) {
                    Text("Nessun abbonamento registrato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            } else {
                ForEach(sortedMemberships) { membership in
                    membershipCard(membership)
                }
            }
        }
    }

    private var sortedMemberships: [Membership] {
        member.memberships.sorted { $0.startDate > $1.startDate }
    }

    private func membershipCard(_ membership: Membership) -> some View {
        AppCard(padding: 14) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(membership.planName)
                            .font(.subheadline.weight(.bold))
                        Text("Dal \(membership.startDate.shortDate) · \(membership.pricePaid.euro)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    StatusBadge(text: membership.status.title, color: membership.status.color)
                    if showsMenu(for: membership) {
                        Menu {
                            if membership.isSuspended {
                                Button {
                                    unfreeze(membership)
                                } label: {
                                    Label("Riattiva", systemImage: "play.circle")
                                }
                            } else if membership.canFreeze() {
                                Button {
                                    freeze(membership)
                                } label: {
                                    Label("Sospendi", systemImage: "pause.circle")
                                }
                            }
                            Button(role: .destructive) {
                                membershipToCancel = membership
                            } label: {
                                Label("Annulla abbonamento", systemImage: "xmark.circle")
                            }
                        } label: {
                            Image(systemName: "ellipsis.circle")
                                .font(.title3)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                HStack(spacing: 12) {
                    Label(membership.creditsDescription, systemImage: "ticket")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Spacer()
                    Text(membership.expiryDescription)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(membership.status.color)
                }
            }
        }
    }

    private func showsMenu(for membership: Membership) -> Bool {
        if membership.isSuspended { return true }
        switch membership.status {
        case .cancelled, .expired, .exhausted:
            return false
        default:
            return true
        }
    }

    // MARK: - Check-ins

    private var checkInsSection: some View {
        let recent = member.checkIns.sorted { $0.date > $1.date }.prefix(6)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Ultimi ingressi")
                .font(.headline)
            AppCard(padding: 14) {
                if recent.isEmpty {
                    Text("Nessun ingresso registrato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    VStack(spacing: 10) {
                        ForEach(Array(recent)) { checkIn in
                            HStack(spacing: 10) {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(checkIn.kind.tint)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(checkIn.kind.title + (checkIn.amountPaid > 0 ? " · \(checkIn.amountPaid.euro)" : ""))
                                        .font(.subheadline.weight(.semibold))
                                    Text("\(checkIn.date.shortDate) \(checkIn.date.shortTime) · \(locationName(checkIn.locationID))")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                            }
                        }
                    }
                }
            }
        }
    }

    // MARK: - Payments

    private var paymentsSection: some View {
        let recent = member.payments.sorted { $0.date > $1.date }.prefix(6)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Pagamenti")
                .font(.headline)
            AppCard(padding: 14) {
                if recent.isEmpty {
                    Text("Nessun pagamento registrato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    VStack(spacing: 12) {
                        ForEach(Array(recent)) { payment in
                            HStack(spacing: 10) {
                                Image(systemName: payment.method.icon)
                                    .foregroundStyle(payment.method.tint)
                                    .frame(width: 24)
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(payment.receiptNumber)
                                        .font(.caption.weight(.semibold))
                                    Text("\(payment.kindDescription) · \(payment.date.shortDate) · \(payment.method.title)")
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Text(payment.amount.euro)
                                    .font(.subheadline.weight(.bold))
                                Button {
                                    shareReceipt(payment)
                                } label: {
                                    Image(systemName: "square.and.arrow.up")
                                        .foregroundStyle(AppTheme.brand)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
        }
    }

    // MARK: - Bookings

    private var bookingsSection: some View {
        let items = member.bookings
            .filter { $0.session != nil && $0.status.isActive }
            .sorted { ($0.session?.startDate ?? .distantFuture) < ($1.session?.startDate ?? .distantFuture) }
            .prefix(6)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Prenotazioni corsi")
                .font(.headline)
            AppCard(padding: 14) {
                if items.isEmpty {
                    Text("Nessuna prenotazione attiva.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    VStack(spacing: 10) {
                        ForEach(Array(items)) { booking in
                            if let session = booking.session {
                                HStack(spacing: 10) {
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(session.title)
                                            .font(.subheadline.weight(.semibold))
                                        Text("\(session.startDate.shortDate) · \(session.timeRange) · \(session.room?.name ?? "Sala")")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    StatusBadge(text: booking.status.title, color: booking.status.color)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private var deleteButton: some View {
        Button(role: .destructive) {
            showDeleteConfirm = true
        } label: {
            Label("Elimina iscritto", systemImage: "trash")
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(AppTheme.danger.opacity(0.10))
                .foregroundStyle(AppTheme.danger)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(.plain)
        .padding(.top, 4)
    }

    // MARK: - Actions

    private var checkInLocation: Location? {
        if let selectedID = app.selectedLocationID,
           let location = locations.first(where: { $0.id == selectedID && $0.isActive }),
           member.membership(validFor: selectedID) != nil {
            return location
        }
        if let activeMembership,
           let location = locations.first(where: { $0.isActive && activeMembership.isValid(for: $0.id) }) {
            return location
        }
        return locations.first(where: \.isActive) ?? locations.first
    }

    private func performCheckIn() {
        guard let location = checkInLocation else {
            errorMessage = "Nessuna sede attiva configurata."
            return
        }
        do {
            _ = try CheckInService.checkIn(
                member: member,
                location: location,
                membership: member.membership(validFor: location.id),
                blockDuplicates: app.blockDuplicateCheckIn,
                operatorName: app.operatorName,
                context: context
            )
            app.showToast("Ingresso registrato in \(location.name)")
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func freeze(_ membership: Membership) {
        guard membership.canFreeze() else {
            app.showToast("Limite di sospensioni raggiunto per questo piano.", style: .error)
            return
        }
        SubscriptionService.freeze(membership, context: context)
        app.showToast("Abbonamento sospeso")
    }

    private func unfreeze(_ membership: Membership) {
        SubscriptionService.unfreeze(membership, context: context)
        app.showToast("Abbonamento riattivato")
    }

    private func shareReceipt(_ payment: Payment) {
        let data = ReceiptService.receiptPDF(
            payment: payment,
            businessName: app.displayBusinessName,
            location: locations.first(where: { $0.id == payment.locationID }),
            member: member
        )
        if let url = ReceiptService.temporaryFile(data: data, name: "ricevuta-\(payment.receiptNumber)", ext: "pdf") {
            shareURL = url
        } else {
            errorMessage = "Impossibile generare la ricevuta."
        }
    }

    private func deleteMember() {
        context.delete(member)
        try? context.save()
        app.showToast("Iscritto eliminato")
        dismiss()
    }

    private func locationName(_ id: UUID?) -> String {
        guard let id else { return "Sede" }
        return locations.first(where: { $0.id == id })?.name ?? "Sede"
    }
}

struct MemberQRSheet: View {
    let member: Member
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(spacing: 20) {
                Spacer(minLength: 10)
                if let image = QRService.image(for: member.cardCode) {
                    Image(uiImage: image)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 230, height: 230)
                        .padding(16)
                        .background(Color.white)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .shadow(color: .black.opacity(0.08), radius: 10, y: 4)
                } else {
                    Image(systemName: "qrcode")
                        .font(.system(size: 120))
                        .foregroundStyle(.secondary)
                }

                VStack(spacing: 6) {
                    Text(member.fullName)
                        .font(.title3.weight(.bold))
                    Text(member.cardCode)
                        .font(.system(.headline, design: .monospaced))
                        .foregroundStyle(AppTheme.brand)
                    Text("Mostra il QR in reception per registrare l'ingresso.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 24)
                }
                Spacer()
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(AppTheme.background)
            .navigationTitle("Tessera iscritto")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Chiudi") { dismiss() }
                }
            }
        }
    }
}

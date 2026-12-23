import SwiftUI
import SwiftData
import UniformTypeIdentifiers

private enum ExcelAlertKind {
    case confirmImport(Data)
    case message
}

private struct ExcelAlert: Identifiable {
    let id = UUID()
    let title: String
    let message: String
    let kind: ExcelAlertKind
}

struct MembersView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Member.lastName) private var members: [Member]
    @State private var search = ""
    @State private var filter: MemberFilter = .all
    @State private var showNewMember = false
    @State private var showImporter = false
    @State private var shareURL: URL?
    @State private var excelAlert: ExcelAlert?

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
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button {
                        exportExcel()
                    } label: {
                        Image(systemName: "square.and.arrow.up")
                    }
                    .accessibilityLabel("Esporta iscritti Excel")
                    Button {
                        showImporter = true
                    } label: {
                        Image(systemName: "square.and.arrow.down")
                    }
                    .accessibilityLabel("Importa iscritti Excel")
                    Button {
                        showNewMember = true
                    } label: {
                        Image(systemName: "plus")
                    }
                    .accessibilityLabel("Nuovo iscritto")
                }
            }
            .sheet(isPresented: $showNewMember) {
                MemberFormView()
            }
            .sheet(isPresented: Binding(
                get: { shareURL != nil },
                set: { if !$0 { shareURL = nil } }
            )) {
                if let shareURL {
                    ActivityView(items: [shareURL])
                }
            }
            .fileImporter(
                isPresented: $showImporter,
                allowedContentTypes: allowedImportTypes
            ) { result in
                handleImportSelection(result)
            }
            .alert(item: $excelAlert) { alert in
                switch alert.kind {
                case .confirmImport(let data):
                    return Alert(
                        title: Text(alert.title),
                        message: Text(alert.message),
                        primaryButton: .default(Text("Importa")) { performImport(data) },
                        secondaryButton: .cancel(Text("Annulla"))
                    )
                case .message:
                    return Alert(
                        title: Text(alert.title),
                        message: Text(alert.message),
                        dismissButton: .default(Text("OK"))
                    )
                }
            }
        }
    }

    private var allowedImportTypes: [UTType] {
        if let xlsx = UTType(filenameExtension: "xlsx") {
            return [xlsx, .spreadsheet]
        }
        return [.spreadsheet, .data]
    }

    private func exportExcel() {
        do {
            let data = try MemberExcelService.export(context: context)
            let dateText = Date.now.shortDate.replacingOccurrences(of: "/", with: "-")
            guard let url = ReceiptService.temporaryFile(data: data, name: "iscritti-\(dateText)", ext: "xlsx") else {
                excelAlert = ExcelAlert(
                    title: "Esportazione non riuscita",
                    message: "Impossibile creare il file Excel.",
                    kind: .message
                )
                return
            }
            shareURL = url
            app.showToast("File Excel iscritti pronto per la condivisione")
        } catch {
            excelAlert = ExcelAlert(
                title: "Esportazione non riuscita",
                message: "Impossibile esportare gli iscritti: \(error.localizedDescription)",
                kind: .message
            )
        }
    }

    private func handleImportSelection(_ result: Result<URL, Error>) {
        switch result {
        case .success(let url):
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            do {
                let data = try Data(contentsOf: url)
                excelAlert = ExcelAlert(
                    title: "Importare gli iscritti?",
                    message: "Il file Excel verrà letto dal foglio \"Iscritti\". Gli iscritti già presenti (stesso codice tessera, codice fiscale o email) saranno aggiornati; gli altri saranno aggiunti. Gli abbonamenti attivi indicati verranno creati o aggiornati. Se una riga non è valida, l'importazione non modifica nulla.",
                    kind: .confirmImport(data)
                )
            } catch {
                excelAlert = ExcelAlert(
                    title: "Importazione non riuscita",
                    message: "Impossibile leggere il file selezionato.",
                    kind: .message
                )
            }
        case .failure(let error):
            if (error as NSError).code == NSUserCancelledError { return }
            excelAlert = ExcelAlert(
                title: "Importazione non riuscita",
                message: "Impossibile leggere il file selezionato: \(error.localizedDescription)",
                kind: .message
            )
        }
    }

    private func performImport(_ data: Data) {
        do {
            let result = try MemberExcelService.`import`(
                data: data,
                actor: app.operatorName,
                context: context
            )
            rescheduleNotifications()
            excelAlert = ExcelAlert(
                title: "Importazione completata",
                message: result.summary,
                kind: .message
            )
            app.showToast("Importazione completata")
        } catch {
            excelAlert = ExcelAlert(
                title: "Importazione non riuscita",
                message: error.localizedDescription,
                kind: .message
            )
        }
    }

    private func rescheduleNotifications() {
        guard app.notificationsEnabled else { return }
        let memberships = (try? context.fetch(FetchDescriptor<Membership>())) ?? []
        NotificationService.shared.scheduleAll(
            memberships: memberships,
            leadDays: app.leadDays,
            lowCreditsThreshold: app.lowCreditThreshold
        )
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

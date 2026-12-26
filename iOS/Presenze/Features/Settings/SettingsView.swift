import SwiftUI
import SwiftData
import UniformTypeIdentifiers

struct SettingsView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query private var memberships: [Membership]

    @State private var showPinSetup = false
    @State private var showImport = false
    @State private var showExportDialog = false
    @State private var exportSections: Set<BackupSection> = BackupSection.all
    @State private var showResetConfirm = false
    @State private var showDemoConfirm = false
    @State private var pendingImport: PendingConfigurationImport?
    @State private var shareURL: URL?
    @State private var errorMessage: String?
    @State private var infoMessage: String?

    var body: some View {
        Form {
            Section("Attività") {
                TextField("Nome attività", text: $app.businessName)
                TextField("Operatore in turno", text: $app.operatorName)
                Text("Il nome viene mostrato su ricevute, report e schermata di blocco.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Section("Sedi e staff") {
                NavigationLink {
                    LocationsView()
                } label: {
                    Label("Sedi e sale", systemImage: "building.2")
                }
                NavigationLink {
                    StaffView()
                } label: {
                    Label("Staff e ruoli", systemImage: "person.2.badge.gearshape")
                }
                NavigationLink {
                    PlansView()
                } label: {
                    Label("Listino e piani", systemImage: "list.bullet.rectangle")
                }
                NavigationLink {
                    CoursesView()
                } label: {
                    Label("Corsi", systemImage: "figure.run")
                }
                NavigationLink {
                    InstructorsView()
                } label: {
                    Label("Istruttori", systemImage: "person.crop.rectangle")
                }
            }

            Section {
                Toggle("Blocca ingressi duplicati", isOn: $app.blockDuplicateCheckIn)
                    .tint(AppTheme.brand)
                Text("Impedisce due ingressi dello stesso iscritto nella stessa sede nello stesso giorno.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } header: {
                Text("Regole check-in")
            }

            Section {
                Toggle("Notifiche scadenze e crediti", isOn: Binding(
                    get: { app.notificationsEnabled },
                    set: { newValue in
                        app.notificationsEnabled = newValue
                        handleNotificationsToggle(newValue)
                    }
                ))
                .tint(AppTheme.brand)

                if app.notificationsEnabled {
                    Stepper("Preavviso scadenza: \(app.leadDays) giorni", value: $app.leadDays, in: 1...30)
                        .onChange(of: app.leadDays) { _, _ in rescheduleNotifications() }
                    Stepper("Avviso crediti bassi: \(app.lowCreditThreshold) ingressi", value: $app.lowCreditThreshold, in: 0...10)
                        .onChange(of: app.lowCreditThreshold) { _, _ in rescheduleNotifications() }
                }
                Text("Ricevi un promemoria sul dispositivo quando un abbonamento sta per scadere o restano pochi ingressi.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } header: {
                Text("Notifiche")
            }

            Section {
                Toggle("Blocco app con PIN", isOn: Binding(
                    get: { app.appLockEnabled },
                    set: { newValue in
                        if newValue {
                            if app.hasPin {
                                app.appLockEnabled = true
                            } else {
                                showPinSetup = true
                            }
                        } else {
                            app.appLockEnabled = false
                            app.biometricEnabled = false
                        }
                    }
                ))
                .tint(AppTheme.brand)

                if app.hasPin {
                    Button("Cambia PIN") {
                        showPinSetup = true
                    }
                    if app.appLockEnabled && BiometricAuth.isAvailable {
                        Toggle("Sblocco con \(BiometricAuth.biometryName)", isOn: $app.biometricEnabled)
                            .tint(AppTheme.brand)
                    }
                }
                Text("Il PIN è salvato in forma cifrata nel Portachiavi del dispositivo. L'app si blocca quando passa in background.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } header: {
                Text("Sicurezza")
            }

            Section {
                Button {
                    exportSections = BackupSection.all
                    showExportDialog = true
                } label: {
                    Label("Esporta configurazione", systemImage: "square.and.arrow.up")
                }
                Button {
                    showImport = true
                } label: {
                    Label("Importa configurazione", systemImage: "square.and.arrow.down")
                }
                Button {
                    showDemoConfirm = true
                } label: {
                    Label("Carica dati dimostrativi", systemImage: "sparkles")
                }
                Button(role: .destructive) {
                    showResetConfirm = true
                } label: {
                    Label("Azzera tutti i dati", systemImage: "trash")
                }
                Text("Puoi scegliere quali sezioni esportare: nell'importazione verranno sostituite solo quelle incluse nel file, mentre le altre restano invariate. Il file può essere importato anche su Presenze Pro per PC (Windows). PIN, blocco app, biometria e permesso notifiche non vengono mai esportati. Conservalo in un luogo sicuro.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } header: {
                Text("Configurazione e dati")
            }

            Section {
                InfoRow(icon: "iphone", title: "App", value: AppInfo.name)
                InfoRow(icon: "checkmark.seal", title: "Versione", value: "\(AppInfo.version) (build \(AppInfo.build))")
                InfoRow(icon: "internaldrive", title: "Archiviazione", value: "Locale sul dispositivo")
                InfoRow(icon: "lock.shield", title: "Privacy", value: "Nessun dato inviato online")
            } header: {
                Text("Informazioni")
            }
        }
        .navigationTitle("Impostazioni")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showPinSetup) {
            PinSetupSheet()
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
        .sheet(isPresented: $showExportDialog) {
            ExportConfigurationSheet(selection: $exportSections) { selected in
                showExportDialog = false
                exportBackup(sections: selected)
            }
        }
        .fileImporter(
            isPresented: $showImport,
            allowedContentTypes: [.json],
            allowsMultipleSelection: false
        ) { result in
            handleImport(result)
        }
        .confirmationDialog(
            "Azzera tutti i dati?",
            isPresented: $showResetConfirm,
            titleVisibility: .visible
        ) {
            Button("Azzera definitivamente", role: .destructive) {
                resetAll()
            }
            Button("Annulla", role: .cancel) {}
        } message: {
            Text("Verranno eliminati sedi, iscritti, abbonamenti, pagamenti, corsi e registro attività. L'operazione non è reversibile.")
        }
        .confirmationDialog(
            "Caricare i dati dimostrativi?",
            isPresented: $showDemoConfirm,
            titleVisibility: .visible
        ) {
            Button("Carica dati dimostrativi") {
                loadDemo()
            }
            Button("Annulla", role: .cancel) {}
        } message: {
            Text("I dati attuali verranno sostituiti con sedi, iscritti, abbonamenti e corsi di esempio.")
        }
        .confirmationDialog(
            pendingImport?.preview.isPartial == true
                ? "Importare le sezioni selezionate?"
                : "Importare la configurazione?",
            isPresented: Binding(
                get: { pendingImport != nil },
                set: { if !$0 { pendingImport = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button(
                pendingImport?.preview.isPartial == true
                    ? "Sostituisci sezioni e importa"
                    : "Sostituisci e importa",
                role: .destructive
            ) {
                if let pending = pendingImport {
                    confirmImport(pending)
                }
            }
            Button("Annulla", role: .cancel) {
                pendingImport = nil
            }
        } message: {
            Text(pendingImport?.preview.summaryText ?? "")
        }
        .alert("Operazione non riuscita", isPresented: Binding(
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
        .alert("Fatto", isPresented: Binding(
            get: { infoMessage != nil },
            set: { if !$0 { infoMessage = nil } }
        )) {
            Button("OK", role: .cancel) { infoMessage = nil }
        } message: {
            Text(infoMessage ?? "")
        }
    }

    // MARK: - Notifications

    private func handleNotificationsToggle(_ enabled: Bool) {
        if enabled {
            Task { @MainActor in
                let granted = await NotificationService.shared.requestAuthorization()
                if granted {
                    rescheduleNotifications()
                } else {
                    app.notificationsEnabled = false
                    errorMessage = "Permesso notifiche non concesso. Puoi abilitarlo dalle Impostazioni di iOS."
                }
            }
        } else {
            NotificationService.shared.cancelAll()
        }
    }

    private func rescheduleNotifications() {
        guard app.notificationsEnabled else { return }
        NotificationService.shared.scheduleAll(
            memberships: memberships,
            leadDays: app.leadDays,
            lowCreditsThreshold: app.lowCreditThreshold
        )
    }

    // MARK: - Backup

    private func exportBackup(sections: Set<BackupSection>) {
        guard !sections.isEmpty else {
            errorMessage = "Seleziona almeno una sezione da esportare."
            return
        }
        do {
            let settings = BackupSettings(
                businessName: app.businessName,
                operatorName: app.operatorName,
                leadDays: app.leadDays,
                lowCreditThreshold: app.lowCreditThreshold,
                blockDuplicateCheckIn: app.blockDuplicateCheckIn,
                selectedLocationID: app.selectedLocationID
            )
            let data = try BackupService.exportData(context: context, settings: settings, sections: sections)
            AuditService.log(
                "Esportazione backup",
                details: "Configurazione JSON v\(BackupService.currentVersion) (\(sections.count) sezioni)",
                actor: app.operatorName,
                context: context
            )
            let stamp = Date.now.formatted(.dateTime.year().month().day().hour().minute())
                .replacingOccurrences(of: "/", with: "-")
                .replacingOccurrences(of: ":", with: "-")
                .replacingOccurrences(of: " ", with: "_")
            if let url = ReceiptService.temporaryFile(data: data, name: "presenzepro-configurazione-\(stamp)", ext: "json") {
                shareURL = url
            } else {
                errorMessage = "Impossibile creare il file di configurazione."
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func handleImport(_ result: Result<[URL], Error>) {
        switch result {
        case .failure(let error):
            errorMessage = error.localizedDescription
        case .success(let urls):
            guard let url = urls.first else { return }
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            do {
                let data = try Data(contentsOf: url)
                let preview = try BackupService.preview(data: data)
                pendingImport = PendingConfigurationImport(data: data, preview: preview)
            } catch {
                errorMessage = "Configurazione non valida: \(error.localizedDescription)"
            }
        }
    }

    private func confirmImport(_ pending: PendingConfigurationImport) {
        pendingImport = nil
        do {
            let result = try BackupService.importData(pending.data, context: context)
            app.applyImportedConfiguration(result)
            AuditService.log(
                "Ripristino backup",
                details: "Configurazione JSON v\(pending.preview.version) (\(pending.preview.sections.count) sezioni)",
                actor: app.operatorName,
                context: context
            )
            if let locations = try? context.fetch(FetchDescriptor<Location>()), locations.isEmpty {
                SeedData.seedIfNeeded(context: context, app: app)
            } else {
                // Una configurazione importata sostituisce i dati: eventuali demo non vanno ricaricati.
                app.demoSeedDone = true
            }
            rescheduleNotifications()
            if pending.preview.isPartial {
                infoMessage = "Sezioni importate: \(pending.preview.selectedSectionsText()). Le altre sezioni non sono state modificate."
            } else {
                infoMessage = "Configurazione importata: \(pending.preview.locations) sedi, \(pending.preview.members) iscritti, \(pending.preview.memberships) abbonamenti."
            }
        } catch {
            errorMessage = "Importazione non riuscita: \(error.localizedDescription)"
        }
    }

    private func resetAll() {
        do {
            try BackupService.clearAll(context: context)
            app.selectedLocationID = nil
            rescheduleNotifications()
            infoMessage = "Tutti i dati sono stati eliminati."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func loadDemo() {
        do {
            try BackupService.clearAll(context: context)
            app.selectedLocationID = nil
            SeedData.seedDemo(context: context, app: app)
            app.demoSeedDone = true
            rescheduleNotifications()
            infoMessage = "Dati dimostrativi caricati."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

}

struct ExportConfigurationSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Binding var selection: Set<BackupSection>
    let onExport: (Set<BackupSection>) -> Void

    var body: some View {
        NavigationStack {
            Form {
                Section("Scelta rapida") {
                    HStack(spacing: 8) {
                        Button("Tutto") { selection = BackupSection.all }
                        Button("Base") { selection = BackupSection.basic }
                        Button("Iscritti e abbonamenti") { selection = BackupSection.membersAndMemberships }
                    }
                    .buttonStyle(.bordered)
                    .font(.caption)
                }

                Section {
                    ForEach(BackupSection.allCases, id: \.self) { section in
                        Toggle(isOn: Binding(
                            get: { selection.contains(section) },
                            set: { newValue in
                                var updated = selection
                                if newValue {
                                    updated.insert(section)
                                } else {
                                    updated.remove(section)
                                }
                                selection = updated
                            }
                        )) {
                            Text(section.label)
                        }
                        .tint(AppTheme.brand)
                    }
                } header: {
                    Text("Sezioni da includere")
                } footer: {
                    Text("Le sezioni non selezionate non verranno incluse nel file e resteranno intatte durante l'importazione. Il file JSON v\(BackupService.currentVersion) è compatibile con Presenze Pro 1.0.4+ e con l'app PC.")
                }
            }
            .navigationTitle("Cosa vuoi esportare?")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Annulla") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Esporta (\(selection.count))") {
                        onExport(selection)
                    }
                    .fontWeight(.semibold)
                    .disabled(selection.isEmpty)
                }
            }
        }
    }
}

struct PinSetupSheet: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var app: AppState

    @State private var pin = ""
    @State private var confirmPin = ""
    @State private var errorText: String?

    var body: some View {
        NavigationStack {
            Form {
                Section("Nuovo PIN") {
                    SecureField("PIN di 4 cifre", text: $pin)
                        .keyboardType(.numberPad)
                        .textContentType(.oneTimeCode)
                    SecureField("Conferma PIN", text: $confirmPin)
                        .keyboardType(.numberPad)
                        .textContentType(.oneTimeCode)
                }
                Section {
                    Text("Il PIN viene richiesto all'apertura dell'app e al ritorno dal background.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if let errorText {
                    Section {
                        Text(errorText)
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(AppTheme.danger)
                    }
                }
            }
            .navigationTitle("Imposta PIN")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Annulla") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Salva") { save() }
                        .fontWeight(.semibold)
                }
            }
        }
    }

    private func save() {
        let digits = pin.filter(\.isNumber)
        let confirmDigits = confirmPin.filter(\.isNumber)
        guard digits.count == 4 else {
            errorText = "Il PIN deve contenere esattamente 4 cifre."
            return
        }
        guard digits == confirmDigits else {
            errorText = "I due PIN non coincidono."
            return
        }
        app.setPin(digits)
        app.appLockEnabled = true
        app.showToast("PIN aggiornato")
        dismiss()
    }
}

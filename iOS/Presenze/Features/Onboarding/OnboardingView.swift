import SwiftUI
import SwiftData
import UniformTypeIdentifiers

struct OnboardingView: View {
    @EnvironmentObject private var app: AppState
    @Environment(\.modelContext) private var context
    @Query private var memberships: [Membership]

    @State private var step = 0
    @State private var businessName = ""
    @State private var locationName = ""
    @State private var city = ""
    @State private var singleEntryPrice: Double = 10
    @State private var pin = ""
    @State private var pinConfirm = ""
    @State private var enableLock = true
    @State private var enableBiometric = false
    @State private var enableDemo = true
    @State private var enableNotifications = true
    @State private var errorMessage: String?
    @State private var showImporter = false
    @State private var pendingImport: PendingConfigurationImport?

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [AppTheme.brandDark, AppTheme.brand],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            ScrollView {
                VStack(spacing: 24) {
                    header
                    if step == 0 {
                        firstStepCard
                    } else {
                        secondStepCard
                    }
                }
                .padding(20)
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .alert("Controlla i dati", isPresented: Binding(
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
        .fileImporter(
            isPresented: $showImporter,
            allowedContentTypes: [.json, .plainText],
            allowsMultipleSelection: false
        ) { result in
            handleImport(result)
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
    }

    private var header: some View {
        VStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(Color.white.opacity(0.14))
                    .frame(width: 84, height: 84)
                Image(systemName: "checkmark.seal.fill")
                    .font(.system(size: 40, weight: .semibold))
                    .foregroundStyle(.white)
            }
            Text(AppInfo.name)
                .font(.system(size: 30, weight: .bold, design: .rounded))
                .foregroundStyle(.white)
            Text("Presenze, abbonamenti e corsi in un'unica app.")
                .font(.subheadline)
                .foregroundStyle(.white.opacity(0.85))
                .multilineTextAlignment(.center)
        }
        .padding(.top, 28)
    }

    private var firstStepCard: some View {
        AppCard(padding: 20) {
            VStack(alignment: .leading, spacing: 16) {
                Text("La tua attività")
                    .font(.title3.weight(.bold))
                Text("Inserisci i dati di base. Potrai aggiungere altre sedi in seguito.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                labeledField("Nome attività", text: $businessName, placeholder: "Es. Studio Fit Milano")
                labeledField("Prima sede", text: $locationName, placeholder: "Es. Sede Centro")
                labeledField("Città", text: $city, placeholder: "Es. Milano")

                VStack(alignment: .leading, spacing: 6) {
                    Text("Prezzo ingresso singolo")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    HStack {
                        TextField("10", value: $singleEntryPrice, format: .number)
                            .keyboardType(.decimalPad)
                            .textFieldStyle(.roundedBorder)
                        Text("€")
                            .font(.headline)
                            .foregroundStyle(.secondary)
                    }
                }

                Button {
                    goToSecondStep()
                } label: {
                    Text("Continua")
                }
                .buttonStyle(PrimaryButtonStyle())
                .padding(.top, 4)

                Button {
                    showImporter = true
                } label: {
                    Label("Importa configurazione", systemImage: "square.and.arrow.down")
                }
                .buttonStyle(SecondaryButtonStyle())
                .padding(.top, 6)

                Text("Hai già usato l'app su un altro dispositivo o sul PC? Importa il file di configurazione JSON esportato dalle Impostazioni per ritrovare sedi, iscritti, abbonamenti, corsi e preferenze. I file parziali sostituiscono solo le sezioni incluse.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
            }
        }
    }

    private var secondStepCard: some View {
        AppCard(padding: 20) {
            VStack(alignment: .leading, spacing: 16) {
                Text("Sicurezza e preferenze")
                    .font(.title3.weight(.bold))

                Toggle(isOn: $enableLock) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Proteggi l'app con un PIN")
                            .font(.subheadline.weight(.semibold))
                        Text("Richiesto a ogni apertura.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .tint(AppTheme.brand)

                if enableLock {
                    VStack(alignment: .leading, spacing: 8) {
                        SecureField("PIN di 4 cifre", text: $pin)
                            .keyboardType(.numberPad)
                            .textFieldStyle(.roundedBorder)
                            .onChange(of: pin) { _, newValue in
                                let filtered = String(newValue.filter(\.isNumber).prefix(4))
                                if filtered != newValue { pin = filtered }
                            }
                        SecureField("Conferma PIN", text: $pinConfirm)
                            .keyboardType(.numberPad)
                            .textFieldStyle(.roundedBorder)
                            .onChange(of: pinConfirm) { _, newValue in
                                let filtered = String(newValue.filter(\.isNumber).prefix(4))
                                if filtered != newValue { pinConfirm = filtered }
                            }
                    }

                    if BiometricAuth.isAvailable {
                        Toggle("Sblocco con \(BiometricAuth.biometryName)", isOn: $enableBiometric)
                            .font(.subheadline)
                            .tint(AppTheme.brand)
                    }
                }

                Divider()

                Toggle(isOn: $enableNotifications) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Avvisi scadenze abbonamenti")
                            .font(.subheadline.weight(.semibold))
                        Text("Notifiche locali prima della scadenza.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .tint(AppTheme.brand)

                Toggle(isOn: $enableDemo) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Carica dati dimostrativi")
                            .font(.subheadline.weight(.semibold))
                        Text("Due sedi, iscritti, abbonamenti e corsi di esempio.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .tint(AppTheme.brand)

                HStack(spacing: 12) {
                    Button {
                        withAnimation { step = 0 }
                    } label: {
                        Text("Indietro")
                    }
                    .buttonStyle(SecondaryButtonStyle())
                    .frame(width: 110)

                    Button {
                        finish()
                    } label: {
                        Text("Inizia")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                }
                .padding(.top, 4)
            }
        }
    }

    private func labeledField(_ title: String, text: Binding<String>, placeholder: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
            TextField(placeholder, text: text)
                .textFieldStyle(.roundedBorder)
                .autocorrectionDisabled()
        }
    }

    private func goToSecondStep() {
        guard !businessName.trimmed.isEmpty else {
            errorMessage = "Inserisci il nome dell'attività."
            return
        }
        guard !locationName.trimmed.isEmpty else {
            errorMessage = "Inserisci il nome della prima sede."
            return
        }
        withAnimation { step = 1 }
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
            app.applyImportedConfiguration(result, completeOnboarding: true)
            if let locations = try? context.fetch(FetchDescriptor<Location>()), locations.isEmpty {
                // Configurazione senza sedi: l'app resta utilizzabile e l'utente potrà crearne una.
                app.selectedLocationID = nil
            }
            if app.notificationsEnabled {
                NotificationService.shared.scheduleAll(
                    memberships: memberships,
                    leadDays: app.leadDays,
                    lowCreditsThreshold: app.lowCreditThreshold
                )
            }
            app.showToast("Configurazione importata")
        } catch {
            errorMessage = "Importazione non riuscita: \(error.localizedDescription)"
        }
    }

    private func finish() {
        let trimmedBusiness = businessName.trimmed
        guard !trimmedBusiness.isEmpty else {
            errorMessage = "Inserisci il nome dell'attività."
            return
        }
        if enableLock {
            guard pin.count == 4 else {
                errorMessage = "Il PIN deve avere 4 cifre."
                return
            }
            guard pin == pinConfirm else {
                errorMessage = "I due PIN non coincidono."
                return
            }
        }

        let location = Location(
            name: locationName.trimmed.isEmpty ? "Sede principale" : locationName.trimmed,
            city: city.trimmed,
            singleEntryPrice: max(singleEntryPrice, 0)
        )
        context.insert(location)
        try? context.save()

        app.businessName = trimmedBusiness
        app.appLockEnabled = enableLock
        app.biometricEnabled = enableLock && enableBiometric && BiometricAuth.isAvailable
        if enableLock {
            app.setPin(pin)
        }
        app.demoDataEnabled = enableDemo
        app.demoSeedDone = false
        app.notificationsEnabled = enableNotifications
        app.selectedLocationID = location.id
        app.completeOnboarding()

        if enableNotifications {
            Task {
                _ = await NotificationService.shared.requestAuthorization()
            }
        }
    }
}

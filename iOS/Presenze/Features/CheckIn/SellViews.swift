import SwiftUI
import SwiftData

struct SellSingleEntryView: View {
    var preselectedMember: Member? = nil

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query(sort: \Member.lastName) private var members: [Member]

    @State private var useGuest = false
    @State private var selectedMemberID: UUID?
    @State private var guestName = ""
    @State private var locationID: UUID?
    @State private var amount: Double = 0
    @State private var method: PaymentMethod = .cash
    @State private var errorMessage: String?
    @State private var didLoad = false
    @State private var showMemberPicker = false

    private var activeLocations: [Location] {
        locations.filter(\.isActive)
    }

    private var selectedMember: Member? {
        guard let selectedMemberID else { return nil }
        return members.first(where: { $0.id == selectedMemberID })
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Cliente") {
                    Picker("Tipo", selection: $useGuest) {
                        Text("Iscritto").tag(false)
                        Text("Ospite").tag(true)
                    }
                    .pickerStyle(.segmented)

                    if useGuest {
                        TextField("Nome e cognome ospite", text: $guestName)
                    } else {
                        Button {
                            showMemberPicker = true
                        } label: {
                            HStack {
                                Text("Iscritto")
                                    .foregroundStyle(.primary)
                                Spacer()
                                Text(selectedMember?.fullName ?? "Seleziona")
                                    .foregroundStyle(selectedMember == nil ? Color.secondary : Color.primary)
                            }
                        }
                    }
                }

                Section("Dettagli") {
                    if activeLocations.isEmpty {
                        Text("Nessuna sede disponibile. Aggiungi una sede dalle impostazioni.")
                            .foregroundStyle(.secondary)
                    } else {
                        Picker("Sede", selection: $locationID) {
                            ForEach(activeLocations) { location in
                                Text(location.name).tag(Optional(location.id))
                            }
                        }

                        HStack {
                            Text("Importo")
                            Spacer()
                            TextField("0", value: $amount, format: .number)
                                .keyboardType(.decimalPad)
                                .multilineTextAlignment(.trailing)
                                .frame(width: 100)
                            Text("€")
                                .foregroundStyle(.secondary)
                        }

                        Picker("Metodo", selection: $method) {
                            ForEach(PaymentMethod.allCases) { item in
                                Label(item.title, systemImage: item.icon).tag(item)
                            }
                        }
                    }
                }

                Section {
                    Button {
                        submit()
                    } label: {
                        Text("Registra pagamento e ingresso")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                    .listRowInsets(EdgeInsets(top: 4, leading: 0, bottom: 4, trailing: 0))
                    .listRowBackground(Color.clear)
                    .disabled(activeLocations.isEmpty)
                }
            }
            .navigationTitle("Ingresso singolo")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Chiudi") { dismiss() }
                }
            }
            .onAppear(perform: loadDefaults)
            .onChange(of: locationID) { _, newValue in
                guard didLoad, let newValue, let location = locations.first(where: { $0.id == newValue }) else { return }
                amount = location.singleEntryPrice
            }
            .sheet(isPresented: $showMemberPicker) {
                MemberPickerSheet { member in
                    selectedMemberID = member.id
                }
            }
            .alert("Attenzione", isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) { errorMessage = nil }
            } message: {
                Text(errorMessage ?? "")
            }
        }
    }

    private func loadDefaults() {
        guard !didLoad else { return }
        didLoad = true
        selectedMemberID = preselectedMember?.id
        useGuest = preselectedMember == nil
        let defaultLocation = activeLocations.first(where: { $0.id == app.selectedLocationID })
            ?? activeLocations.first
        locationID = defaultLocation?.id
        amount = defaultLocation?.singleEntryPrice ?? 0
    }

    private func submit() {
        guard let location = activeLocations.first(where: { $0.id == locationID }) else {
            errorMessage = "Seleziona una sede."
            return
        }
        let member = useGuest ? nil : selectedMember
        if !useGuest && member == nil {
            errorMessage = "Seleziona un iscritto."
            return
        }
        if useGuest && guestName.trimmed.isEmpty {
            errorMessage = "Inserisci il nome dell'ospite."
            return
        }

        do {
            _ = try CheckInService.sellSingleEntry(
                member: member,
                guestName: useGuest ? guestName : "",
                location: location,
                amount: max(amount, 0),
                method: method,
                operatorName: app.operatorName,
                context: context
            )
            app.showToast("Ingresso singolo registrato")
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

struct SellMembershipView: View {
    var preselectedMember: Member? = nil
    var preselectedPlan: MembershipPlan? = nil

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \MembershipPlan.name) private var plans: [MembershipPlan]
    @Query(sort: \Location.name) private var locations: [Location]
    @Query(sort: \Member.lastName) private var members: [Member]

    @State private var selectedMemberID: UUID?
    @State private var planID: UUID?
    @State private var locationID: UUID?
    @State private var startDate = Date.now
    @State private var price: Double = 0
    @State private var method: PaymentMethod = .cash
    @State private var registerCheckIn = true
    @State private var errorMessage: String?
    @State private var didLoad = false
    @State private var showMemberPicker = false

    private var activeLocations: [Location] {
        locations.filter(\.isActive)
    }

    private var selectedMember: Member? {
        guard let selectedMemberID else { return nil }
        return members.first(where: { $0.id == selectedMemberID })
    }

    private var selectedPlan: MembershipPlan? {
        guard let planID else { return nil }
        return plans.first(where: { $0.id == planID })
    }

    private var availablePlans: [MembershipPlan] {
        plans.filter { plan in
            guard plan.isActive else { return false }
            if let locationID {
                return plan.isValid(for: locationID)
            }
            return true
        }
    }

    private var expiryPreview: String {
        guard let plan = selectedPlan else { return "—" }
        let start = startDate.startOfDay
        let end: Date?
        switch plan.type {
        case .time:
            end = Calendar.current.date(byAdding: .day, value: max(plan.durationDays, 1), to: start)
        case .credits:
            end = plan.validityDays > 0
                ? Calendar.current.date(byAdding: .day, value: plan.validityDays, to: start)
                : nil
        }
        return end?.shortDate ?? "Nessuna scadenza"
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Iscritto") {
                    Button {
                        showMemberPicker = true
                    } label: {
                        HStack {
                            Text("Iscritto")
                                .foregroundStyle(.primary)
                            Spacer()
                            Text(selectedMember?.fullName ?? "Seleziona")
                                .foregroundStyle(selectedMember == nil ? Color.secondary : Color.primary)
                        }
                    }
                }

                Section("Abbonamento") {
                    if activeLocations.isEmpty {
                        Text("Nessuna sede disponibile. Aggiungi una sede dalle impostazioni.")
                            .foregroundStyle(.secondary)
                    } else {
                        Picker("Sede", selection: $locationID) {
                            ForEach(activeLocations) { location in
                                Text(location.name).tag(Optional(location.id))
                            }
                        }

                        if availablePlans.isEmpty {
                            Text("Nessun piano attivo valido per questa sede. Creane uno nel listino.")
                                .foregroundStyle(.secondary)
                        } else {
                            Picker("Piano", selection: $planID) {
                                ForEach(availablePlans) { plan in
                                    Text("\(plan.name) · \(plan.price.euro)").tag(Optional(plan.id))
                                }
                            }
                        }

                        if let plan = selectedPlan {
                            Text(plan.typeDescription)
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }

                        DatePicker("Data inizio", selection: $startDate, displayedComponents: .date)

                        HStack {
                            Text("Prezzo")
                            Spacer()
                            TextField("0", value: $price, format: .number)
                                .keyboardType(.decimalPad)
                                .multilineTextAlignment(.trailing)
                                .frame(width: 100)
                            Text("€")
                                .foregroundStyle(.secondary)
                        }

                        Picker("Metodo", selection: $method) {
                            ForEach(PaymentMethod.allCases) { item in
                                Label(item.title, systemImage: item.icon).tag(item)
                            }
                        }
                    }
                }

                Section("Riepilogo") {
                    InfoRow(icon: "calendar", title: "Scadenza", value: expiryPreview)
                    InfoRow(icon: "eurosign.circle", title: "Totale da incassare", value: max(price, 0).euro)
                    if startDate.startOfDay <= Date.now.startOfDay {
                        Toggle("Registra anche l'ingresso di oggi", isOn: $registerCheckIn)
                            .tint(AppTheme.brand)
                    }
                }

                Section {
                    Button {
                        submit()
                    } label: {
                        Text("Conferma e incassa")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                    .listRowInsets(EdgeInsets(top: 4, leading: 0, bottom: 4, trailing: 0))
                    .listRowBackground(Color.clear)
                    .disabled(activeLocations.isEmpty || selectedMember == nil || selectedPlan == nil)
                }
            }
            .navigationTitle(preselectedMember == nil ? "Nuovo abbonamento" : "Vendi abbonamento")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Chiudi") { dismiss() }
                }
            }
            .onAppear(perform: loadDefaults)
            .onChange(of: planID) { _, newValue in
                guard didLoad, let plan = plans.first(where: { $0.id == newValue }) else { return }
                price = plan.price
            }
            .onChange(of: locationID) { _, newValue in
                guard didLoad, let newValue else { return }
                if let current = selectedPlan, current.isValid(for: newValue) { return }
                if let first = plans.first(where: { $0.isActive && $0.isValid(for: newValue) }) {
                    planID = first.id
                    price = first.price
                } else {
                    planID = nil
                }
            }
            .sheet(isPresented: $showMemberPicker) {
                MemberPickerSheet { member in
                    selectedMemberID = member.id
                }
            }
            .alert("Attenzione", isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) { errorMessage = nil }
            } message: {
                Text(errorMessage ?? "")
            }
        }
    }

    private func loadDefaults() {
        guard !didLoad else { return }
        didLoad = true
        selectedMemberID = preselectedMember?.id

        let defaultLocation = activeLocations.first(where: { $0.id == app.selectedLocationID })
            ?? activeLocations.first
        locationID = defaultLocation?.id

        if let preselectedPlan {
            planID = preselectedPlan.id
            price = preselectedPlan.price
        } else if let defaultLocation,
                  let first = plans.first(where: { $0.isActive && $0.isValid(for: defaultLocation.id) }) {
            planID = first.id
            price = first.price
        } else if let first = plans.first(where: \.isActive) {
            planID = first.id
            price = first.price
        }
    }

    private func submit() {
        guard let member = selectedMember else {
            errorMessage = "Seleziona un iscritto."
            return
        }
        guard let plan = selectedPlan else {
            errorMessage = "Seleziona un piano."
            return
        }
        guard let location = activeLocations.first(where: { $0.id == locationID }) else {
            errorMessage = "Seleziona una sede."
            return
        }

        let start = startDate.startOfDay
        do {
            let membership = try SubscriptionService.sell(
                member: member,
                plan: plan,
                location: location,
                startDate: start,
                price: max(price, 0),
                method: method,
                operatorName: app.operatorName,
                context: context
            )

            if registerCheckIn && start <= Date.now.startOfDay {
                do {
                    _ = try CheckInService.checkIn(
                        member: member,
                        location: location,
                        membership: membership,
                        blockDuplicates: app.blockDuplicateCheckIn,
                        operatorName: app.operatorName,
                        context: context
                    )
                    app.showToast("Abbonamento venduto e ingresso registrato")
                } catch {
                    app.showToast("Abbonamento venduto. Ingresso non registrato: \(error.localizedDescription)", style: .info)
                }
            } else {
                app.showToast("Abbonamento venduto")
            }
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

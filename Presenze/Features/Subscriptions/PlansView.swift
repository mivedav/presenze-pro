import SwiftUI
import SwiftData

struct PlansView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \MembershipPlan.name) private var plans: [MembershipPlan]
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var showNewPlan = false
    @State private var planToEdit: MembershipPlan?

    var body: some View {
        List {
            if plans.isEmpty {
                EmptyStateView(
                    icon: "list.bullet.rectangle",
                    title: "Nessun piano",
                    message: "Crea il primo piano di abbonamento con il pulsante +."
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(plans) { plan in
                    PlanRow(plan: plan, locations: locations)
                        .contentShape(Rectangle())
                        .onTapGesture { planToEdit = plan }
                        .listRowBackground(AppTheme.card)
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                delete(plan)
                            } label: {
                                Label("Elimina", systemImage: "trash")
                            }
                        }
                }
            }
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
        .background(AppTheme.background)
        .navigationTitle("Listino e piani")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showNewPlan = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showNewPlan) {
            PlanFormView()
                .environmentObject(app)
        }
        .sheet(item: $planToEdit) { plan in
            PlanFormView(plan: plan)
                .environmentObject(app)
        }
    }

    private func delete(_ plan: MembershipPlan) {
        context.delete(plan)
        try? context.save()
        app.showToast("Piano eliminato")
    }
}

struct PlanRow: View {
    let plan: MembershipPlan
    let locations: [Location]

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: plan.type.icon)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(AppTheme.color(hex: plan.colorHex))
                .frame(width: 40, height: 40)
                .background(AppTheme.color(hex: plan.colorHex).opacity(0.12))
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(plan.name)
                        .font(.subheadline.weight(.semibold))
                    if !plan.isActive {
                        StatusBadge(text: "Disattivo", color: .gray)
                    }
                }
                Text(plan.typeDescription)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(locationsText)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }

            Spacer(minLength: 4)

            VStack(alignment: .trailing, spacing: 3) {
                Text(plan.price.euro)
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(AppTheme.brand)
                Text(plan.type.title)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
    }

    private var locationsText: String {
        if plan.allowedLocationIDs.isEmpty { return "Valido in tutte le sedi" }
        let names = locations.filter { plan.allowedLocationIDs.contains($0.id) }.map(\.name)
        return names.isEmpty ? "Valido in tutte le sedi" : "Sedi: \(names.joined(separator: ", "))"
    }
}

struct PlanFormView: View {
    let plan: MembershipPlan?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var name: String
    @State private var type: PlanType
    @State private var price: Double
    @State private var credits: Int
    @State private var durationDays: Int
    @State private var validityDays: Int
    @State private var graceDays: Int
    @State private var maxFreezes: Int
    @State private var allowedLocationIDs: [UUID]
    @State private var colorHex: String
    @State private var notes: String
    @State private var isActive: Bool
    @State private var errorMessage: String?

    init(plan: MembershipPlan? = nil) {
        self.plan = plan
        _name = State(initialValue: plan?.name ?? "")
        _type = State(initialValue: plan?.type ?? .time)
        _price = State(initialValue: plan?.price ?? 0)
        _credits = State(initialValue: max(plan?.credits ?? 10, 1))
        _durationDays = State(initialValue: max(plan?.durationDays ?? 30, 1))
        _validityDays = State(initialValue: plan?.validityDays ?? 0)
        _graceDays = State(initialValue: plan?.graceDays ?? 0)
        _maxFreezes = State(initialValue: plan?.maxFreezes ?? 1)
        _allowedLocationIDs = State(initialValue: plan?.allowedLocationIDs ?? [])
        _colorHex = State(initialValue: plan?.colorHex ?? "#0E7C6B")
        _notes = State(initialValue: plan?.notes ?? "")
        _isActive = State(initialValue: plan?.isActive ?? true)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Piano") {
                    TextField("Nome del piano", text: $name)
                    Picker("Tipo", selection: $type) {
                        ForEach(PlanType.allCases) { item in
                            Text(item.title).tag(item)
                        }
                    }
                    .pickerStyle(.segmented)
                    .disabled(plan != nil)
                    Text(type.shortDescription)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    if plan != nil {
                        Text("Il tipo di piano non è modificabile dopo la creazione.")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                    Toggle("Piano attivo", isOn: $isActive)
                        .tint(AppTheme.brand)
                }

                Section("Prezzo e validità") {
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

                    if type == .credits {
                        Stepper("Ingressi inclusi: \(credits)", value: $credits, in: 1...200)
                        Stepper(
                            "Validità: \(validityDays == 0 ? "nessuna scadenza" : "\(validityDays) giorni")",
                            value: $validityDays,
                            in: 0...730,
                            step: 30
                        )
                    } else {
                        Stepper("Durata: \(durationDays) giorni", value: $durationDays, in: 1...730, step: 1)
                    }

                    Stepper("Tolleranza scadenza: \(graceDays) giorni", value: $graceDays, in: 0...30)
                    Stepper("Sospensioni incluse: \(maxFreezes)", value: $maxFreezes, in: 0...10)
                }

                Section {
                    if locations.isEmpty {
                        Text("Nessuna sede configurata.")
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(locations.filter(\.isActive)) { location in
                            Toggle(location.name, isOn: binding(for: location.id))
                                .tint(AppTheme.brand)
                        }
                    }
                    Text("Se non selezioni alcuna sede, il piano è valido in tutte.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                } header: {
                    Text("Sedi valide")
                }

                Section("Colore") {
                    HStack(spacing: 12) {
                        ForEach(AppTheme.palette, id: \.self) { hex in
                            Button {
                                colorHex = hex
                            } label: {
                                Circle()
                                    .fill(AppTheme.color(hex: hex))
                                    .frame(width: 30, height: 30)
                                    .overlay(
                                        Circle()
                                            .strokeBorder(Color.primary, lineWidth: colorHex == hex ? 2 : 0)
                                            .padding(-4)
                                    )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 4)
                }

                Section("Note") {
                    TextField("Descrizione o condizioni", text: $notes, axis: .vertical)
                        .lineLimit(2...5)
                }
            }
            .navigationTitle(plan == nil ? "Nuovo piano" : "Modifica piano")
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
            .alert("Controlla i dati", isPresented: Binding(
                get: { errorMessage != nil },
                set: { if !$0 { errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) { errorMessage = nil }
            } message: {
                Text(errorMessage ?? "")
            }
        }
    }

    private func binding(for locationID: UUID) -> Binding<Bool> {
        Binding(
            get: { allowedLocationIDs.contains(locationID) },
            set: { isOn in
                if isOn {
                    if !allowedLocationIDs.contains(locationID) {
                        allowedLocationIDs.append(locationID)
                    }
                } else {
                    allowedLocationIDs.removeAll { $0 == locationID }
                }
            }
        )
    }

    private func save() {
        let trimmedName = name.trimmed
        guard !trimmedName.isEmpty else {
            errorMessage = "Inserisci il nome del piano."
            return
        }
        guard price >= 0 else {
            errorMessage = "Il prezzo non può essere negativo."
            return
        }

        if let plan {
            plan.name = trimmedName
            plan.price = price
            plan.credits = type == .credits ? credits : 0
            plan.durationDays = type == .time ? durationDays : 0
            plan.validityDays = type == .credits ? validityDays : 0
            plan.graceDays = graceDays
            plan.maxFreezes = maxFreezes
            plan.allowedLocationIDs = allowedLocationIDs
            plan.colorHex = colorHex
            plan.notes = notes
            plan.isActive = isActive
            try? context.save()
            app.showToast("Piano aggiornato")
        } else {
            let newPlan = MembershipPlan(
                name: trimmedName,
                type: type,
                price: price,
                credits: type == .credits ? credits : 0,
                durationDays: type == .time ? durationDays : 0,
                validityDays: type == .credits ? validityDays : 0,
                graceDays: graceDays,
                maxFreezes: maxFreezes,
                allowedLocationIDs: allowedLocationIDs,
                colorHex: colorHex,
                notes: notes,
                isActive: isActive
            )
            context.insert(newPlan)
            try? context.save()
            app.showToast("Piano creato")
        }
        dismiss()
    }
}

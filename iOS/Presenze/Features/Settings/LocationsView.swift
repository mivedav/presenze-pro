import SwiftUI
import SwiftData

struct LocationsView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var showNewLocation = false
    @State private var locationToEdit: Location?
    @State private var locationToDelete: Location?

    var body: some View {
        List {
            if locations.isEmpty {
                EmptyStateView(
                    icon: "building.2",
                    title: "Nessuna sede",
                    message: "Aggiungi la prima sede con il pulsante +."
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(locations) { location in
                    LocationRow(location: location)
                        .contentShape(Rectangle())
                        .onTapGesture { locationToEdit = location }
                        .listRowBackground(AppTheme.card)
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                locationToDelete = location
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
        .navigationTitle("Sedi e sale")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showNewLocation = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showNewLocation) {
            LocationFormView()
                .environmentObject(app)
        }
        .sheet(item: $locationToEdit) { location in
            LocationFormView(location: location)
                .environmentObject(app)
        }
        .confirmationDialog(
            "Eliminare la sede?",
            isPresented: Binding(
                get: { locationToDelete != nil },
                set: { if !$0 { locationToDelete = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Elimina sede e sale", role: .destructive) {
                if let locationToDelete {
                    if app.selectedLocationID == locationToDelete.id {
                        app.selectedLocationID = nil
                    }
                    context.delete(locationToDelete)
                    try? context.save()
                    app.showToast("Sede eliminata")
                }
                locationToDelete = nil
            }
            Button("Annulla", role: .cancel) {
                locationToDelete = nil
            }
        } message: {
            Text("Verranno eliminate anche le sale collegate. Iscritti e abbonamenti restano archiviati.")
        }
    }
}

struct LocationRow: View {
    let location: Location

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "building.2.fill")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(AppTheme.color(hex: location.colorHex))
                .frame(width: 40, height: 40)
                .background(AppTheme.color(hex: location.colorHex).opacity(0.12))
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(location.name)
                        .font(.subheadline.weight(.semibold))
                    if !location.isActive {
                        StatusBadge(text: "Disattiva", color: .gray)
                    }
                }
                if !location.fullAddress.isEmpty {
                    Text(location.fullAddress)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
                Text("\(location.rooms.count) sale · ingresso \(location.singleEntryPrice.euro)")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 4)
        }
        .padding(.vertical, 4)
    }
}

struct LocationFormView: View {
    let location: Location?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState

    @State private var name: String
    @State private var address: String
    @State private var city: String
    @State private var postalCode: String
    @State private var phone: String
    @State private var email: String
    @State private var openingHours: String
    @State private var singleEntryPrice: Double
    @State private var colorHex: String
    @State private var isActive: Bool
    @State private var rooms: [RoomDraft]
    @State private var errorMessage: String?
    @State private var newRoomName = ""
    @State private var newRoomCapacity = 12

    init(location: Location? = nil) {
        self.location = location
        _name = State(initialValue: location?.name ?? "")
        _address = State(initialValue: location?.address ?? "")
        _city = State(initialValue: location?.city ?? "")
        _postalCode = State(initialValue: location?.postalCode ?? "")
        _phone = State(initialValue: location?.phone ?? "")
        _email = State(initialValue: location?.email ?? "")
        _openingHours = State(initialValue: location?.openingHours ?? "Lun-Ven 07:00-22:00")
        _singleEntryPrice = State(initialValue: location?.singleEntryPrice ?? 10)
        _colorHex = State(initialValue: location?.colorHex ?? "#0E7C6B")
        _isActive = State(initialValue: location?.isActive ?? true)
        _rooms = State(initialValue: (location?.rooms ?? []).map {
            RoomDraft(id: $0.id, name: $0.name, capacity: $0.capacity)
        })
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Sede") {
                    TextField("Nome sede", text: $name)
                    Toggle("Sede attiva", isOn: $isActive)
                        .tint(AppTheme.brand)
                }

                Section("Indirizzo e contatti") {
                    TextField("Indirizzo", text: $address)
                    TextField("Città", text: $city)
                    TextField("CAP", text: $postalCode)
                        .keyboardType(.numberPad)
                    TextField("Telefono", text: $phone)
                        .keyboardType(.phonePad)
                    TextField("Email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    TextField("Orari di apertura", text: $openingHours)
                }

                Section("Tariffe") {
                    HStack {
                        Text("Ingresso singolo")
                        Spacer()
                        TextField("0", value: $singleEntryPrice, format: .number)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.trailing)
                            .frame(width: 100)
                        Text("€")
                            .foregroundStyle(.secondary)
                    }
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

                Section("Sale") {
                    if rooms.isEmpty {
                        Text("Nessuna sala configurata.")
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(rooms) { room in
                            HStack {
                                Image(systemName: "square.grid.2x2")
                                    .foregroundStyle(AppTheme.brand)
                                Text(room.name)
                                Spacer()
                                Text("\(room.capacity) posti")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .onDelete { offsets in
                            rooms.remove(atOffsets: offsets)
                        }
                    }

                    HStack(spacing: 8) {
                        TextField("Nuova sala", text: $newRoomName)
                        Stepper("\(newRoomCapacity)", value: $newRoomCapacity, in: 1...100)
                            .fixedSize()
                        Button("Aggiungi") {
                            addRoom()
                        }
                        .font(.caption.weight(.semibold))
                        .disabled(newRoomName.trimmed.isEmpty)
                    }
                }
            }
            .navigationTitle(location == nil ? "Nuova sede" : "Modifica sede")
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

    private func addRoom() {
        let trimmed = newRoomName.trimmed
        guard !trimmed.isEmpty else { return }
        rooms.append(RoomDraft(id: UUID(), name: trimmed, capacity: newRoomCapacity))
        newRoomName = ""
        newRoomCapacity = 12
    }

    private func save() {
        let trimmedName = name.trimmed
        guard !trimmedName.isEmpty else {
            errorMessage = "Inserisci il nome della sede."
            return
        }
        guard singleEntryPrice >= 0 else {
            errorMessage = "Il prezzo dell'ingresso non può essere negativo."
            return
        }

        let savedLocation: Location
        if let location {
            location.name = trimmedName
            location.address = address.trimmed
            location.city = city.trimmed
            location.postalCode = postalCode.trimmed
            location.phone = phone.trimmed
            location.email = email.trimmed
            location.openingHours = openingHours
            location.singleEntryPrice = singleEntryPrice
            location.colorHex = colorHex
            location.isActive = isActive
            savedLocation = location
        } else {
            let newLocation = Location(
                name: trimmedName,
                address: address.trimmed,
                city: city.trimmed,
                postalCode: postalCode.trimmed,
                phone: phone.trimmed,
                email: email.trimmed,
                colorHex: colorHex,
                openingHours: openingHours,
                singleEntryPrice: singleEntryPrice,
                isActive: isActive
            )
            context.insert(newLocation)
            savedLocation = newLocation
        }

        syncRooms(for: savedLocation)
        try? context.save()
        AuditService.log(location == nil ? "Nuova sede" : "Modifica sede", details: trimmedName, actor: app.operatorName, context: context)
        app.showToast(location == nil ? "Sede creata" : "Sede aggiornata")
        dismiss()
    }

    private func syncRooms(for location: Location) {
        let draftIDs = Set(rooms.map(\.id))
        let existingRooms = location.rooms
        for existing in existingRooms where !draftIDs.contains(existing.id) {
            context.delete(existing)
        }
        for draft in rooms {
            if let existing = existingRooms.first(where: { $0.id == draft.id }) {
                existing.name = draft.name
                existing.capacity = draft.capacity
            } else {
                let room = Room(id: draft.id, name: draft.name, capacity: draft.capacity, location: location)
                context.insert(room)
            }
        }
    }
}

struct RoomDraft: Identifiable {
    let id: UUID
    var name: String
    var capacity: Int
}

struct StaffView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \StaffUser.name) private var staff: [StaffUser]
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var showNewStaff = false
    @State private var staffToEdit: StaffUser?

    var body: some View {
        List {
            Section {
                ForEach(staff) { user in
                    HStack(spacing: 12) {
                        Image(systemName: user.role.icon)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(AppTheme.brand)
                            .frame(width: 38, height: 38)
                            .background(AppTheme.brand.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                        VStack(alignment: .leading, spacing: 2) {
                            Text(user.name)
                                .font(.subheadline.weight(.semibold))
                            Text("\(user.role.title) · \(locationName(user.locationID))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        if !user.isActive {
                            StatusBadge(text: "Disattivo", color: .gray)
                        }
                    }
                    .contentShape(Rectangle())
                    .onTapGesture { staffToEdit = user }
                    .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                        Button(role: .destructive) {
                            context.delete(user)
                            try? context.save()
                            app.showToast("Membro dello staff eliminato")
                        } label: {
                            Label("Elimina", systemImage: "trash")
                        }
                    }
                }
            } footer: {
                Text("I ruoli servono a organizzare chi lavora in reception e in sala. L'accesso all'app è protetto dal PIN o dal blocco biometrico del dispositivo.")
            }
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
        .background(AppTheme.background)
        .navigationTitle("Staff e ruoli")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showNewStaff = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showNewStaff) {
            StaffFormView()
                .environmentObject(app)
        }
        .sheet(item: $staffToEdit) { user in
            StaffFormView(user: user)
                .environmentObject(app)
        }
    }

    private func locationName(_ id: UUID?) -> String {
        guard let id else { return "Tutte le sedi" }
        return locations.first(where: { $0.id == id })?.name ?? "Sede"
    }
}

struct StaffFormView: View {
    let user: StaffUser?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var name: String
    @State private var role: StaffRole
    @State private var locationID: UUID?
    @State private var isActive: Bool
    @State private var errorMessage: String?

    init(user: StaffUser? = nil) {
        self.user = user
        _name = State(initialValue: user?.name ?? "")
        _role = State(initialValue: user?.role ?? .receptionist)
        _locationID = State(initialValue: user?.locationID)
        _isActive = State(initialValue: user?.isActive ?? true)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Persona") {
                    TextField("Nome e cognome", text: $name)
                    Picker("Ruolo", selection: $role) {
                        ForEach(StaffRole.allCases) { item in
                            Label(item.title, systemImage: item.icon).tag(item)
                        }
                    }
                    Picker("Sede principale", selection: $locationID) {
                        Text("Tutte le sedi").tag(UUID?.none)
                        ForEach(locations) { location in
                            Text(location.name).tag(Optional(location.id))
                        }
                    }
                    Toggle("Attivo", isOn: $isActive)
                        .tint(AppTheme.brand)
                }
            }
            .navigationTitle(user == nil ? "Nuovo membro staff" : "Modifica staff")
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

    private func save() {
        let trimmed = name.trimmed
        guard !trimmed.isEmpty else {
            errorMessage = "Inserisci il nome."
            return
        }
        if let user {
            user.name = trimmed
            user.role = role
            user.locationID = locationID
            user.isActive = isActive
            try? context.save()
            app.showToast("Staff aggiornato")
        } else {
            let newUser = StaffUser(name: trimmed, role: role, locationID: locationID, isActive: isActive)
            context.insert(newUser)
            try? context.save()
            app.showToast("Staff aggiunto")
        }
        dismiss()
    }
}

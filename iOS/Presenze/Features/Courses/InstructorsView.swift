import SwiftUI
import SwiftData

struct InstructorsView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Instructor.lastName) private var instructors: [Instructor]

    @State private var showNewInstructor = false
    @State private var instructorToEdit: Instructor?

    var body: some View {
        List {
            if instructors.isEmpty {
                EmptyStateView(
                    icon: "person.crop.rectangle",
                    title: "Nessun istruttore",
                    message: "Aggiungi gli istruttori per assegnarli ai corsi e controllarne la disponibilità."
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(instructors) { instructor in
                    InstructorRow(instructor: instructor)
                        .contentShape(Rectangle())
                        .onTapGesture { instructorToEdit = instructor }
                        .listRowBackground(AppTheme.card)
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                context.delete(instructor)
                                try? context.save()
                                app.showToast("Istruttore eliminato")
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
        .navigationTitle("Istruttori")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showNewInstructor = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showNewInstructor) {
            InstructorFormView()
                .environmentObject(app)
        }
        .sheet(item: $instructorToEdit) { instructor in
            InstructorFormView(instructor: instructor)
                .environmentObject(app)
        }
    }
}

struct InstructorRow: View {
    let instructor: Instructor

    var body: some View {
        HStack(spacing: 12) {
            AvatarView(
                initials: instructor.initials,
                color: AppTheme.color(hex: instructor.colorHex),
                size: 42
            )
            VStack(alignment: .leading, spacing: 2) {
                Text(instructor.fullName)
                    .font(.subheadline.weight(.semibold))
                Text(instructor.phone.isEmpty ? (instructor.email.isEmpty ? "Nessun contatto" : instructor.email) : instructor.phone)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            if !instructor.isActive {
                StatusBadge(text: "Disattivo", color: .gray)
            }
        }
        .padding(.vertical, 4)
    }
}

struct InstructorFormView: View {
    let instructor: Instructor?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]

    @State private var firstName: String
    @State private var lastName: String
    @State private var phone: String
    @State private var email: String
    @State private var colorHex: String
    @State private var locationIDs: [UUID]
    @State private var isActive: Bool
    @State private var notes: String
    @State private var errorMessage: String?

    init(instructor: Instructor? = nil) {
        self.instructor = instructor
        _firstName = State(initialValue: instructor?.firstName ?? "")
        _lastName = State(initialValue: instructor?.lastName ?? "")
        _phone = State(initialValue: instructor?.phone ?? "")
        _email = State(initialValue: instructor?.email ?? "")
        _colorHex = State(initialValue: instructor?.colorHex ?? "#2563EB")
        _locationIDs = State(initialValue: instructor?.locationIDs ?? [])
        _isActive = State(initialValue: instructor?.isActive ?? true)
        _notes = State(initialValue: instructor?.notes ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Anagrafica") {
                    TextField("Nome", text: $firstName)
                    TextField("Cognome", text: $lastName)
                    TextField("Telefono", text: $phone)
                        .keyboardType(.phonePad)
                    TextField("Email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    Toggle("Istruttore attivo", isOn: $isActive)
                        .tint(AppTheme.brand)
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
                    Text("Se non selezioni alcuna sede, l'istruttore è disponibile in tutte.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                } header: {
                    Text("Sedi di attività")
                }

                Section("Note") {
                    TextField("Note interne", text: $notes, axis: .vertical)
                        .lineLimit(2...5)
                }
            }
            .navigationTitle(instructor == nil ? "Nuovo istruttore" : "Modifica istruttore")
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
            get: { locationIDs.contains(locationID) },
            set: { isOn in
                if isOn {
                    if !locationIDs.contains(locationID) {
                        locationIDs.append(locationID)
                    }
                } else {
                    locationIDs.removeAll { $0 == locationID }
                }
            }
        )
    }

    private func save() {
        let first = firstName.trimmed
        let last = lastName.trimmed
        guard !first.isEmpty, !last.isEmpty else {
            errorMessage = "Inserisci nome e cognome."
            return
        }

        if let instructor {
            instructor.firstName = first
            instructor.lastName = last
            instructor.phone = phone.trimmed
            instructor.email = email.trimmed
            instructor.colorHex = colorHex
            instructor.locationIDs = locationIDs
            instructor.isActive = isActive
            instructor.notes = notes
            try? context.save()
            app.showToast("Istruttore aggiornato")
        } else {
            let newInstructor = Instructor(
                firstName: first,
                lastName: last,
                phone: phone.trimmed,
                email: email.trimmed,
                colorHex: colorHex,
                locationIDs: locationIDs,
                isActive: isActive,
                notes: notes
            )
            context.insert(newInstructor)
            try? context.save()
            app.showToast("Istruttore creato")
        }
        dismiss()
    }
}

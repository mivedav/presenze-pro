import SwiftUI
import SwiftData

struct MemberFormView: View {
    let member: Member?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var allMembers: [Member]

    @State private var firstName: String
    @State private var lastName: String
    @State private var phone: String
    @State private var email: String
    @State private var hasBirthDate: Bool
    @State private var birthDate: Date
    @State private var taxCode: String
    @State private var cardCode: String
    @State private var isActive: Bool
    @State private var allowedLocationIDs: [UUID]
    @State private var gdprConsent: Bool
    @State private var marketingConsent: Bool
    @State private var notes: String
    @State private var errorMessage: String?

    init(member: Member? = nil) {
        self.member = member
        _firstName = State(initialValue: member?.firstName ?? "")
        _lastName = State(initialValue: member?.lastName ?? "")
        _phone = State(initialValue: member?.phone ?? "")
        _email = State(initialValue: member?.email ?? "")
        _hasBirthDate = State(initialValue: member?.birthDate != nil)
        _birthDate = State(initialValue: member?.birthDate ?? Calendar.current.date(byAdding: .year, value: -25, to: .now) ?? .now)
        _taxCode = State(initialValue: member?.taxCode ?? "")
        _cardCode = State(initialValue: member?.cardCode ?? "")
        _isActive = State(initialValue: member?.isActive ?? true)
        _allowedLocationIDs = State(initialValue: member?.allowedLocationIDs ?? [])
        _gdprConsent = State(initialValue: member?.gdprConsent ?? false)
        _marketingConsent = State(initialValue: member?.marketingConsent ?? false)
        _notes = State(initialValue: member?.notes ?? "")
    }

    private var isEditing: Bool { member != nil }

    var body: some View {
        NavigationStack {
            Form {
                Section("Anagrafica") {
                    TextField("Nome", text: $firstName)
                        .textContentType(.givenName)
                    TextField("Cognome", text: $lastName)
                        .textContentType(.familyName)
                    TextField("Telefono", text: $phone)
                        .keyboardType(.phonePad)
                    TextField("Email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    Toggle("Data di nascita", isOn: $hasBirthDate)
                        .tint(AppTheme.brand)
                    if hasBirthDate {
                        DatePicker("Nascita", selection: $birthDate, displayedComponents: .date)
                    }
                    TextField("Codice fiscale", text: $taxCode)
                        .textInputAutocapitalization(.characters)
                        .autocorrectionDisabled()
                }

                Section("Tessera") {
                    HStack {
                        TextField("Codice tessera", text: $cardCode)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                        Button("Genera") {
                            cardCode = generateCardCode()
                        }
                        .font(.caption.weight(.semibold))
                    }
                    Toggle("Iscritto attivo", isOn: $isActive)
                        .tint(AppTheme.brand)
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
                    Text("Se non selezioni alcuna sede, l'iscritto può accedere a tutte.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                } header: {
                    Text("Sedi abilitate")
                }

                Section("Consensi") {
                    Toggle("Consenso privacy (GDPR)", isOn: $gdprConsent)
                        .tint(AppTheme.brand)
                    Toggle("Consenso comunicazioni commerciali", isOn: $marketingConsent)
                        .tint(AppTheme.brand)
                }

                Section("Note") {
                    TextField("Note interne", text: $notes, axis: .vertical)
                        .lineLimit(3...6)
                }
            }
            .navigationTitle(isEditing ? "Modifica iscritto" : "Nuovo iscritto")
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

    private func generateCardCode() -> String {
        let existing = Set(allMembers.map { $0.cardCode.uppercased() })
        var code = ""
        repeat {
            code = "T-\(Int.random(in: 100000...999999))"
        } while existing.contains(code)
        return code
    }

    private func save() {
        let first = firstName.trimmed
        let last = lastName.trimmed
        guard !first.isEmpty else {
            errorMessage = "Inserisci il nome."
            return
        }
        guard !last.isEmpty else {
            errorMessage = "Inserisci il cognome."
            return
        }

        var code = cardCode.trimmed.uppercased()
        if code.isEmpty {
            code = generateCardCode()
        }

        if let member {
            member.firstName = first
            member.lastName = last
            member.phone = phone.trimmed
            member.email = email.trimmed
            member.birthDate = hasBirthDate ? birthDate : nil
            member.taxCode = taxCode.trimmed.uppercased()
            member.cardCode = code
            member.isActive = isActive
            member.allowedLocationIDs = allowedLocationIDs
            member.gdprConsent = gdprConsent
            member.marketingConsent = marketingConsent
            member.notes = notes
            try? context.save()
            AuditService.log("Modifica iscritto", details: "\(first) \(last)", actor: app.operatorName, context: context)
            app.showToast("Iscritto aggiornato")
        } else {
            let newMember = Member(
                firstName: first,
                lastName: last,
                phone: phone.trimmed,
                email: email.trimmed,
                birthDate: hasBirthDate ? birthDate : nil,
                taxCode: taxCode.trimmed.uppercased(),
                cardCode: code,
                isActive: isActive,
                allowedLocationIDs: allowedLocationIDs,
                gdprConsent: gdprConsent,
                marketingConsent: marketingConsent,
                notes: notes
            )
            context.insert(newMember)
            try? context.save()
            AuditService.log("Nuovo iscritto", details: "\(first) \(last)", actor: app.operatorName, context: context)
            app.showToast("Iscritto creato")
        }
        dismiss()
    }
}

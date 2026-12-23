import SwiftUI
import SwiftData

struct CoursesView: View {
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Course.name) private var courses: [Course]

    @State private var showNewCourse = false
    @State private var courseToEdit: Course?
    @State private var courseToDelete: Course?
    @State private var shareURL: URL?
    @State private var exportError: String?

    var body: some View {
        List {
            if courses.isEmpty {
                EmptyStateView(
                    icon: "figure.run",
                    title: "Nessun corso",
                    message: "Crea il primo corso con il pulsante +. Potrai generare automaticamente le lezioni in calendario."
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(courses) { course in
                    CourseRow(course: course)
                        .contentShape(Rectangle())
                        .onTapGesture { courseToEdit = course }
                        .listRowBackground(AppTheme.card)
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                courseToDelete = course
                            } label: {
                                Label("Elimina", systemImage: "trash")
                            }
                            Button {
                                generate(course)
                            } label: {
                                Label("Genera lezioni", systemImage: "calendar.badge.plus")
                            }
                            .tint(AppTheme.brand)
                        }
                }
            }
        }
        .listStyle(.insetGrouped)
        .scrollContentBackground(.hidden)
        .background(AppTheme.background)
        .navigationTitle("Corsi")
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Menu {
                    ForEach(CourseExportGroup.allCases) { group in
                        Button("Excel per \(group.label.lowercased())") {
                            exportCourses(group)
                        }
                    }
                } label: {
                    Image(systemName: "square.and.arrow.up")
                }
                .accessibilityLabel("Esporta corsi Excel")
                Button {
                    showNewCourse = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel("Nuovo corso")
            }
        }
        .sheet(isPresented: $showNewCourse) {
            CourseFormView()
                .environmentObject(app)
        }
        .sheet(item: $courseToEdit) { course in
            CourseFormView(course: course)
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
        .alert("Esportazione non riuscita", isPresented: Binding(
            get: { exportError != nil },
            set: { if !$0 { exportError = nil } }
        )) {
            Button("OK", role: .cancel) { exportError = nil }
        } message: {
            Text(exportError ?? "")
        }
        .confirmationDialog(
            "Eliminare il corso?",
            isPresented: Binding(
                get: { courseToDelete != nil },
                set: { if !$0 { courseToDelete = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Elimina corso e lezioni", role: .destructive) {
                if let courseToDelete {
                    context.delete(courseToDelete)
                    try? context.save()
                    app.showToast("Corso eliminato")
                }
                courseToDelete = nil
            }
            Button("Annulla", role: .cancel) {
                courseToDelete = nil
            }
        } message: {
            Text("Verranno eliminate anche tutte le lezioni e le prenotazioni collegate.")
        }
    }

    private func generate(_ course: Course) {
        let count = SchedulingService.generateSessions(for: course, weeks: 8, context: context)
        if count > 0 {
            app.showToast("\(count) nuove lezioni generate")
        } else {
            app.showToast("Nessuna nuova lezione da generare", style: .info)
        }
    }

    private func exportCourses(_ group: CourseExportGroup) {
        do {
            let data = try CourseExcelService.export(context: context, groupBy: group)
            let dateText = Date.now.shortDate.replacingOccurrences(of: "/", with: "-")
            guard let url = ReceiptService.temporaryFile(
                data: data,
                name: "corsi-per-\(group.fileSlug)-\(dateText)",
                ext: "xlsx"
            ) else {
                exportError = "Impossibile creare il file Excel."
                return
            }
            shareURL = url
            app.showToast("File Excel corsi pronto per la condivisione")
        } catch {
            exportError = "Impossibile esportare i corsi: \(error.localizedDescription)"
        }
    }
}

struct CourseRow: View {
    let course: Course

    var body: some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 3)
                .fill(AppTheme.color(hex: course.colorHex))
                .frame(width: 5, height: 54)

            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(course.name)
                        .font(.subheadline.weight(.semibold))
                    if !course.isActive {
                        StatusBadge(text: "Disattivo", color: .gray)
                    }
                }
                Text(course.scheduleDescription)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.color(hex: course.colorHex))
                Text("\(course.location?.name ?? "Tutte le sedi") · \(course.room?.name ?? "Sala da definire") · \(course.instructor?.fullName ?? "Istruttore da definire")")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
                Text("\(course.durationMinutes) min · capienza \(course.capacity) · \(course.upcomingSessions.count) lezioni in programma")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 4)
    }
}

struct CourseFormView: View {
    let course: Course?

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var rooms: [Room]
    @Query(sort: \Instructor.lastName) private var instructors: [Instructor]

    @State private var name: String
    @State private var details: String
    @State private var colorHex: String
    @State private var locationID: UUID?
    @State private var roomID: UUID?
    @State private var instructorID: UUID?
    @State private var capacity: Int
    @State private var durationMinutes: Int
    @State private var weekday: Int
    @State private var startTime: Date
    @State private var isActive: Bool
    @State private var generateSessions: Bool
    @State private var errorMessage: String?
    @State private var didLoad = false

    init(course: Course? = nil) {
        self.course = course
        _name = State(initialValue: course?.name ?? "")
        _details = State(initialValue: course?.details ?? "")
        _colorHex = State(initialValue: course?.colorHex ?? "#0E7C6B")
        _locationID = State(initialValue: course?.location?.id)
        _roomID = State(initialValue: course?.room?.id)
        _instructorID = State(initialValue: course?.instructor?.id)
        _capacity = State(initialValue: course?.capacity ?? 12)
        _durationMinutes = State(initialValue: course?.durationMinutes ?? 60)
        _weekday = State(initialValue: course?.weekday ?? 2)
        let defaultTime = Calendar.current.date(
            bySettingHour: course?.startHour ?? 18,
            minute: course?.startMinute ?? 0,
            second: 0,
            of: .now
        ) ?? .now
        _startTime = State(initialValue: defaultTime)
        _isActive = State(initialValue: course?.isActive ?? true)
        _generateSessions = State(initialValue: course == nil)
    }

    private var availableRooms: [Room] {
        if let locationID {
            return rooms.filter { $0.location?.id == locationID }.sorted { $0.name < $1.name }
        }
        return rooms.sorted { $0.name < $1.name }
    }

    private var availableInstructors: [Instructor] {
        instructors.filter { instructor in
            guard instructor.isActive else { return false }
            if let locationID {
                return instructor.locationIDs.isEmpty || instructor.locationIDs.contains(locationID)
            }
            return true
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Dettagli") {
                    TextField("Nome del corso", text: $name)
                    TextField("Descrizione", text: $details, axis: .vertical)
                        .lineLimit(2...4)
                    Toggle("Corso attivo", isOn: $isActive)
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

                Section("Sede e sala") {
                    Picker("Sede", selection: $locationID) {
                        Text("Nessuna sede").tag(UUID?.none)
                        ForEach(locations.filter(\.isActive)) { location in
                            Text(location.name).tag(Optional(location.id))
                        }
                    }
                    .onChange(of: locationID) { _, _ in
                        guard didLoad else { return }
                        if let roomID, !availableRooms.contains(where: { $0.id == roomID }) {
                            self.roomID = nil
                        }
                        if let instructorID, !availableInstructors.contains(where: { $0.id == instructorID }) {
                            self.instructorID = nil
                        }
                    }

                    Picker("Sala", selection: $roomID) {
                        Text("Sala da definire").tag(UUID?.none)
                        ForEach(availableRooms) { room in
                            Text("\(room.name) (cap. \(room.capacity))").tag(Optional(room.id))
                        }
                    }

                    Picker("Istruttore", selection: $instructorID) {
                        Text("Istruttore da definire").tag(UUID?.none)
                        ForEach(availableInstructors) { instructor in
                            Text(instructor.fullName).tag(Optional(instructor.id))
                        }
                    }
                }

                Section("Orario ricorrente") {
                    Picker("Giorno", selection: $weekday) {
                        ForEach([2, 3, 4, 5, 6, 7, 1], id: \.self) { day in
                            Text(Date.weekdayName(for: day)).tag(day)
                        }
                    }
                    DatePicker("Inizio", selection: $startTime, displayedComponents: .hourAndMinute)
                    Stepper("Durata: \(durationMinutes) minuti", value: $durationMinutes, in: 15...240, step: 15)
                    Stepper("Capienza: \(capacity) posti", value: $capacity, in: 1...80)
                    if course != nil {
                        Text("Le modifiche a giorno e orario valgono per le lezioni generate da ora in poi.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                if isActive {
                    Section("Calendario") {
                        Toggle("Genera lezioni per le prossime 8 settimane", isOn: $generateSessions)
                            .tint(AppTheme.brand)
                    }
                }
            }
            .navigationTitle(course == nil ? "Nuovo corso" : "Modifica corso")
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
            .onAppear {
                guard !didLoad else { return }
                didLoad = true
                if locationID == nil {
                    locationID = locations.first(where: { $0.id == app.selectedLocationID && $0.isActive })?.id
                        ?? locations.first(where: \.isActive)?.id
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
        let trimmedName = name.trimmed
        guard !trimmedName.isEmpty else {
            errorMessage = "Inserisci il nome del corso."
            return
        }

        let components = Calendar.current.dateComponents([.hour, .minute], from: startTime)
        let hour = components.hour ?? 18
        let minute = components.minute ?? 0
        let location = locations.first(where: { $0.id == locationID })
        let room = availableRooms.first(where: { $0.id == roomID })
        let instructor = availableInstructors.first(where: { $0.id == instructorID })

        let savedCourse: Course
        if let course {
            course.name = trimmedName
            course.details = details
            course.colorHex = colorHex
            course.location = location
            course.room = room
            course.instructor = instructor
            course.capacity = capacity
            course.durationMinutes = durationMinutes
            course.weekday = weekday
            course.startHour = hour
            course.startMinute = minute
            course.isActive = isActive
            savedCourse = course
        } else {
            let newCourse = Course(
                name: trimmedName,
                details: details,
                colorHex: colorHex,
                location: location,
                room: room,
                instructor: instructor,
                capacity: capacity,
                durationMinutes: durationMinutes,
                weekday: weekday,
                startHour: hour,
                startMinute: minute,
                isActive: isActive
            )
            context.insert(newCourse)
            savedCourse = newCourse
        }

        try? context.save()

        var generated = 0
        if generateSessions && isActive {
            generated = SchedulingService.generateSessions(for: savedCourse, weeks: 8, context: context)
        }

        if generated > 0 {
            app.showToast("Corso salvato · \(generated) lezioni generate")
        } else {
            app.showToast("Corso salvato")
        }
        dismiss()
    }
}

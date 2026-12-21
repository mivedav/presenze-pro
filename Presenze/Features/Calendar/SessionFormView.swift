import SwiftUI
import SwiftData

struct SessionFormView: View {
    var defaultDate: Date = .now

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query(sort: \Course.name) private var courses: [Course]
    @Query private var rooms: [Room]
    @Query(sort: \Instructor.lastName) private var instructors: [Instructor]

    @State private var courseID: UUID?
    @State private var startDate = Date.now
    @State private var roomID: UUID?
    @State private var instructorID: UUID?
    @State private var capacityText = ""
    @State private var notes = ""
    @State private var errorMessage: String?
    @State private var didLoad = false

    private var activeCourses: [Course] {
        courses.filter(\.isActive)
    }

    private var selectedCourse: Course? {
        guard let courseID else { return nil }
        return courses.first(where: { $0.id == courseID })
    }

    private var availableRooms: [Room] {
        guard let course = selectedCourse else { return [] }
        if let locationID = course.location?.id {
            return rooms
                .filter { $0.location?.id == locationID }
                .sorted { $0.name < $1.name }
        }
        return rooms.sorted { $0.name < $1.name }
    }

    private var availableInstructors: [Instructor] {
        guard let course = selectedCourse else { return [] }
        return instructors.filter { instructor in
            guard instructor.isActive else { return false }
            if let locationID = course.location?.id {
                return instructor.locationIDs.isEmpty || instructor.locationIDs.contains(locationID)
            }
            return true
        }
    }

    private var selectedRoom: Room? {
        guard let roomID else { return nil }
        return rooms.first(where: { $0.id == roomID })
    }

    private var selectedInstructor: Instructor? {
        guard let instructorID else { return nil }
        return instructors.first(where: { $0.id == instructorID })
    }

    private var liveConflicts: [String] {
        guard let course = selectedCourse else { return [] }
        let end = Calendar.current.date(byAdding: .minute, value: course.durationMinutes, to: startDate) ?? startDate
        return SchedulingService.conflicts(
            start: startDate,
            end: end,
            roomID: roomID,
            instructorID: instructorID,
            excluding: nil,
            context: context
        )
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Corso") {
                    if activeCourses.isEmpty {
                        Text("Nessun corso attivo. Creane uno dalla sezione Corsi.")
                            .foregroundStyle(.secondary)
                    } else {
                        Picker("Corso", selection: $courseID) {
                            ForEach(activeCourses) { course in
                                Text(course.name).tag(Optional(course.id))
                            }
                        }
                        if let course = selectedCourse {
                            Text("\(course.scheduleDescription) · \(course.durationMinutes) minuti · \(course.location?.name ?? "Tutte le sedi")")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }

                Section("Data e ora") {
                    DatePicker("Data", selection: $startDate, displayedComponents: .date)
                    DatePicker("Inizio", selection: $startDate, displayedComponents: .hourAndMinute)
                    if let course = selectedCourse {
                        let end = Calendar.current.date(byAdding: .minute, value: course.durationMinutes, to: startDate) ?? startDate
                        InfoRow(icon: "clock", title: "Fine prevista", value: end.shortTime)
                    }
                }

                Section("Sala e istruttore") {
                    Picker("Sala", selection: $roomID) {
                        Text("Nessuna sala").tag(UUID?.none)
                        ForEach(availableRooms) { room in
                            Text("\(room.name) (cap. \(room.capacity))").tag(Optional(room.id))
                        }
                    }
                    Picker("Istruttore", selection: $instructorID) {
                        Text("Nessun istruttore").tag(UUID?.none)
                        ForEach(availableInstructors) { instructor in
                            Text(instructor.fullName).tag(Optional(instructor.id))
                        }
                    }
                }

                Section("Dettagli") {
                    TextField("Capienza (default: \(selectedCourse?.capacity ?? 0))", text: $capacityText)
                        .keyboardType(.numberPad)
                    TextField("Note", text: $notes, axis: .vertical)
                        .lineLimit(2...4)
                }

                if !liveConflicts.isEmpty {
                    Section("Conflitti rilevati") {
                        ForEach(liveConflicts, id: \.self) { conflict in
                            Label(conflict, systemImage: "exclamationmark.triangle.fill")
                                .font(.footnote)
                                .foregroundStyle(AppTheme.danger)
                        }
                    }
                }
            }
            .navigationTitle("Nuova lezione")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Annulla") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Crea") { save() }
                        .fontWeight(.semibold)
                        .disabled(selectedCourse == nil || !liveConflicts.isEmpty)
                }
            }
            .onAppear(perform: loadDefaults)
            .onChange(of: courseID) { _, newValue in
                guard didLoad, let newValue, let course = courses.first(where: { $0.id == newValue }) else { return }
                applyCourse(course)
            }
            .alert("Impossibile creare la lezione", isPresented: Binding(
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
        startDate = defaultDate.startOfDay
        if let first = activeCourses.first {
            applyCourse(first)
        }
    }

    private func applyCourse(_ course: Course) {
        courseID = course.id
        roomID = course.room?.id
        instructorID = course.instructor?.id
        let day = startDate.startOfDay
        if let combined = Calendar.current.date(
            bySettingHour: course.startHour,
            minute: course.startMinute,
            second: 0,
            of: day
        ) {
            startDate = combined
        }
    }

    private func save() {
        guard let course = selectedCourse else {
            errorMessage = "Seleziona un corso."
            return
        }
        let capacity = Int(capacityText.trimmed).flatMap { $0 > 0 ? $0 : nil }
        do {
            _ = try SchedulingService.createSession(
                course: course,
                startDate: startDate,
                room: selectedRoom,
                instructor: selectedInstructor,
                capacity: capacity,
                notes: notes,
                context: context
            )
            app.showToast("Lezione creata")
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

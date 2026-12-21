import SwiftUI
import SwiftData

struct CalendarView: View {
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var sessions: [CourseSession]
    @Query private var courses: [Course]

    @State private var selectedDate = Date.now.startOfDay
    @State private var showNewSession = false

    private var calendar: Calendar { Calendar.current }

    private var weekDays: [Date] {
        let start = calendar.startOfWeek(for: selectedDate)
        return (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: start) }
    }

    private var daySessions: [CourseSession] {
        sessions
            .filter { session in
                guard calendar.isDate(session.startDate, inSameDayAs: selectedDate) else { return false }
                if let selectedID = app.selectedLocationID {
                    return session.course?.location?.id == selectedID
                }
                return true
            }
            .sorted { $0.startDate < $1.startDate }
    }

    private var hasActiveCourses: Bool {
        courses.contains { $0.isActive }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    weekHeader
                    weekStrip

                    HStack {
                        Text("Lezioni del \(selectedDate.dayMonth)")
                            .font(.headline)
                        Spacer()
                        Text("\(daySessions.filter { !$0.isCancelled }.count)")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(AppTheme.brand)
                    }

                    if daySessions.isEmpty {
                        AppCard {
                            EmptyStateView(
                                icon: "calendar",
                                title: "Nessuna lezione",
                                message: "Non ci sono corsi in programma per questo giorno."
                            )
                        }
                    } else {
                        VStack(spacing: 10) {
                            ForEach(daySessions) { session in
                                NavigationLink {
                                    SessionDetailView(session: session)
                                } label: {
                                    SessionRow(session: session)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    if !hasActiveCourses {
                        AppCard {
                            VStack(alignment: .leading, spacing: 8) {
                                Label("Nessun corso attivo", systemImage: "figure.run")
                                    .font(.subheadline.weight(.semibold))
                                Text("Crea i tuoi corsi dalla sezione Corsi in Altro, poi genera il calendario delle lezioni.")
                                    .font(.footnote)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }

                    NavigationLink {
                        CoursesView()
                    } label: {
                        Label("Gestisci corsi e orari", systemImage: "figure.run")
                    }
                    .buttonStyle(SecondaryButtonStyle())
                }
                .padding(16)
            }
            .background(AppTheme.background)
            .navigationTitle("Calendario")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button {
                        showNewSession = true
                    } label: {
                        Image(systemName: "plus")
                    }
                    .disabled(!hasActiveCourses)
                    LocationPickerMenu()
                }
            }
            .sheet(isPresented: $showNewSession) {
                SessionFormView(defaultDate: selectedDate)
                    .environmentObject(app)
            }
        }
    }

    private var weekHeader: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(selectedDate.monthYear)
                    .font(.title3.weight(.bold))
                Text(selectedDate.longDate)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Button {
                moveWeek(-1)
            } label: {
                Image(systemName: "chevron.left")
                    .frame(width: 32, height: 32)
                    .background(AppTheme.card)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
            Button("Oggi") {
                selectedDate = Date.now.startOfDay
            }
            .font(.caption.weight(.semibold))
            .foregroundStyle(AppTheme.brand)
            Button {
                moveWeek(1)
            } label: {
                Image(systemName: "chevron.right")
                    .frame(width: 32, height: 32)
                    .background(AppTheme.card)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
        }
    }

    private var weekStrip: some View {
        HStack(spacing: 6) {
            ForEach(weekDays, id: \.self) { day in
                dayButton(day)
            }
        }
    }

    private func dayButton(_ day: Date) -> some View {
        let isSelected = calendar.isDate(day, inSameDayAs: selectedDate)
        let isToday = calendar.isDateInToday(day)
        let count = sessionCount(on: day)
        return Button {
            selectedDate = day.startOfDay
        } label: {
            VStack(spacing: 4) {
                Text(day.weekdayShort)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(isSelected ? Color.white.opacity(0.85) : Color.secondary)
                Text("\(calendar.component(.day, from: day))")
                    .font(.system(.headline, design: .rounded))
                    .foregroundStyle(isSelected ? Color.white : (isToday ? AppTheme.brand : Color.primary))
                Circle()
                    .fill(count > 0 ? (isSelected ? Color.white : AppTheme.accent) : Color.clear)
                    .frame(width: 5, height: 5)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
            .background(isSelected ? AppTheme.brand : AppTheme.card)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(Color.primary.opacity(isSelected ? 0 : 0.05), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private func sessionCount(on day: Date) -> Int {
        sessions.filter { session in
            guard calendar.isDate(session.startDate, inSameDayAs: day), !session.isCancelled else { return false }
            if let selectedID = app.selectedLocationID {
                return session.course?.location?.id == selectedID
            }
            return true
        }.count
    }

    private func moveWeek(_ delta: Int) {
        if let newDate = calendar.date(byAdding: .day, value: delta * 7, to: selectedDate) {
            selectedDate = newDate.startOfDay
        }
    }
}

struct SessionRow: View {
    let session: CourseSession

    var body: some View {
        HStack(spacing: 12) {
            VStack(spacing: 2) {
                Text(session.startDate.shortTime)
                    .font(.subheadline.weight(.bold))
                Text(session.endDate.shortTime)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
            .frame(width: 48)

            RoundedRectangle(cornerRadius: 2)
                .fill(AppTheme.color(hex: session.course?.colorHex ?? "#0E7C6B"))
                .frame(width: 4, height: 58)

            VStack(alignment: .leading, spacing: 4) {
                Text(session.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(session.isCancelled ? Color.secondary : Color.primary)
                    .strikethrough(session.isCancelled)
                Text("\(session.room?.name ?? "Sala") · \(session.instructor?.fullName ?? "Istruttore")")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                HStack(spacing: 6) {
                    StatusBadge(
                        text: "\(session.occupancyText) posti",
                        color: session.isFull ? AppTheme.danger : AppTheme.success
                    )
                    if session.isCancelled {
                        StatusBadge(text: "Annullata", color: .gray)
                    } else if !session.waitlistBookings.isEmpty {
                        StatusBadge(text: "Attesa \(session.waitlistBookings.count)", color: AppTheme.warning)
                    }
                }
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AppTheme.card)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(Color.primary.opacity(0.05), lineWidth: 1)
        )
    }
}

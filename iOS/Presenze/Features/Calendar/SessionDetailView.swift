import SwiftUI
import SwiftData

struct SessionDetailView: View {
    let session: CourseSession

    @Environment(\.modelContext) private var context
    @EnvironmentObject private var app: AppState
    @Query private var allBookings: [Booking]

    @State private var showAddBooking = false
    @State private var showCancelConfirm = false
    @State private var errorMessage: String?

    private var confirmedBookings: [Booking] {
        allBookings
            .filter { $0.session?.id == session.id && ($0.status == .confirmed || $0.status == .attended) }
            .sorted { ($0.member?.lastName ?? "") < ($1.member?.lastName ?? "") }
    }

    private var waitlistBookings: [Booking] {
        allBookings
            .filter { $0.session?.id == session.id && $0.status == .waitlist }
            .sorted { $0.createdAt < $1.createdAt }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                headerCard

                if !session.isCancelled {
                    Button {
                        showAddBooking = true
                    } label: {
                        Label("Prenota iscritto", systemImage: "person.badge.plus")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                }

                bookingsCard
                waitlistCard

                if !session.isCancelled {
                    Button(role: .destructive) {
                        showCancelConfirm = true
                    } label: {
                        Label("Annulla lezione", systemImage: "xmark.circle")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(AppTheme.danger.opacity(0.10))
                            .foregroundStyle(AppTheme.danger)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(16)
        }
        .background(AppTheme.background)
        .navigationTitle("Dettaglio lezione")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showAddBooking) {
            MemberPickerSheet(title: "Prenota iscritto") { member in
                addBooking(member)
            }
            .environmentObject(app)
        }
        .confirmationDialog(
            "Annullare la lezione?",
            isPresented: $showCancelConfirm,
            titleVisibility: .visible
        ) {
            Button("Annulla lezione", role: .destructive) {
                session.isCancelled = true
                try? context.save()
                app.showToast("Lezione annullata")
            }
            Button("Indietro", role: .cancel) {}
        } message: {
            Text("Le prenotazioni esistenti resteranno visibili ma la lezione non sarà più attiva.")
        }
        .alert("Prenotazione non riuscita", isPresented: Binding(
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
    }

    private var headerCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .top) {
                    HStack(spacing: 8) {
                        Circle()
                            .fill(AppTheme.color(hex: session.course?.colorHex ?? "#0E7C6B"))
                            .frame(width: 10, height: 10)
                        Text(session.title)
                            .font(.title3.weight(.bold))
                    }
                    Spacer()
                    if session.isCancelled {
                        StatusBadge(text: "Annullata", color: .gray)
                    } else {
                        StatusBadge(
                            text: session.isFull ? "Completa" : "Disponibile",
                            color: session.isFull ? AppTheme.danger : AppTheme.success
                        )
                    }
                }

                if let details = session.course?.details, !details.isEmpty {
                    Text(details)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }

                Divider()

                InfoRow(icon: "calendar", title: "Data", value: session.startDate.longDate)
                InfoRow(icon: "clock", title: "Orario", value: session.timeRange)
                InfoRow(
                    icon: "mappin.and.ellipse",
                    title: "Sede",
                    value: session.room?.location?.name ?? session.course?.location?.name ?? "—"
                )
                InfoRow(icon: "square.grid.2x2", title: "Sala", value: session.room?.name ?? "—")
                InfoRow(icon: "person", title: "Istruttore", value: session.instructor?.fullName ?? "—")
                InfoRow(
                    icon: "person.3",
                    title: "Posti occupati",
                    value: "\(confirmedBookings.count)/\(session.effectiveCapacity)"
                )

                if !session.notes.isEmpty {
                    Divider()
                    Text(session.notes)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
    }

    private var bookingsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Prenotati")
                    .font(.headline)
                Spacer()
                Text("\(confirmedBookings.count)/\(session.effectiveCapacity)")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(AppTheme.brand)
            }

            AppCard(padding: 14) {
                if confirmedBookings.isEmpty {
                    Text("Nessuna prenotazione per questa lezione.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    VStack(spacing: 12) {
                        ForEach(confirmedBookings) { booking in
                            bookingRow(booking)
                        }
                    }
                }
            }
        }
    }

    private var waitlistCard: some View {
        Group {
            if !waitlistBookings.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("Lista d'attesa")
                            .font(.headline)
                        Spacer()
                        Text("\(waitlistBookings.count)")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(AppTheme.warning)
                    }

                    AppCard(padding: 14) {
                        VStack(spacing: 12) {
                            ForEach(waitlistBookings) { booking in
                                bookingRow(booking)
                            }
                        }
                    }
                }
            }
        }
    }

    private func bookingRow(_ booking: Booking) -> some View {
        HStack(spacing: 10) {
            AvatarView(
                initials: booking.member?.initials ?? "?",
                color: AppTheme.color(hex: session.course?.colorHex ?? "#0E7C6B"),
                size: 36
            )
            VStack(alignment: .leading, spacing: 1) {
                Text(booking.member?.fullName ?? "Iscritto")
                    .font(.subheadline.weight(.semibold))
                Text(booking.status.title)
                    .font(.caption)
                    .foregroundStyle(booking.status.color)
            }
            Spacer()
            Menu {
                if booking.status == .confirmed {
                    Button {
                        SchedulingService.markAttended(booking, context: context)
                        app.showToast("Presenza registrata")
                    } label: {
                        Label("Segna presente", systemImage: "checkmark.circle")
                    }
                    Button {
                        SchedulingService.markNoShow(booking, context: context)
                        app.showToast("Assenza registrata", style: .info)
                    } label: {
                        Label("Segna assente", systemImage: "person.crop.circle.badge.xmark")
                    }
                }
                if booking.status == .confirmed || booking.status == .waitlist {
                    Button(role: .destructive) {
                        SchedulingService.cancel(booking: booking, context: context)
                        app.showToast("Prenotazione annullata")
                    } label: {
                        Label("Annulla prenotazione", systemImage: "trash")
                    }
                }
            } label: {
                Image(systemName: "ellipsis.circle")
                    .font(.title3)
                    .foregroundStyle(.secondary)
                    .padding(.vertical, 4)
            }
        }
    }

    private func addBooking(_ member: Member) {
        do {
            let booking = try SchedulingService.book(member: member, session: session, context: context)
            if booking.status == .waitlist {
                app.showToast("\(member.fullName) aggiunto in lista d'attesa", style: .info)
            } else {
                app.showToast("Prenotazione confermata per \(member.fullName)")
            }
        } catch {
            let message = error.localizedDescription
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                errorMessage = message
            }
        }
    }
}

import SwiftUI
import SwiftData
import Charts

struct DashboardView: View {
    @EnvironmentObject private var app: AppState
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var checkIns: [CheckIn]
    @Query private var payments: [Payment]
    @Query private var memberships: [Membership]
    @Query private var sessions: [CourseSession]

    @State private var showNewMember = false
    @State private var showSellEntry = false
    @State private var showSellMembership = false

    private var selectedLocationID: UUID? { app.selectedLocationID }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    header
                    quickActions
                    kpiGrid
                    alertsCard
                    revenueCard
                    sessionsCard
                }
                .padding(16)
            }
            .background(AppTheme.background)
            .navigationTitle("Dashboard")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    LocationPickerMenu()
                }
            }
            .sheet(isPresented: $showNewMember) {
                MemberFormView()
            }
            .sheet(isPresented: $showSellEntry) {
                SellSingleEntryView()
            }
            .sheet(isPresented: $showSellMembership) {
                SellMembershipView()
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(app.displayBusinessName)
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.brand)
                .textCase(.uppercase)
            Text("Ciao, \(app.operatorName)")
                .font(.title2.weight(.bold))
            Text(Date.now.longDate)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
    }

    private var quickActions: some View {
        HStack(spacing: 10) {
            quickAction(title: "Nuovo iscritto", icon: "person.badge.plus") {
                showNewMember = true
            }
            quickAction(title: "Ingresso", icon: "ticket") {
                showSellEntry = true
            }
            quickAction(title: "Abbonamento", icon: "creditcard") {
                showSellMembership = true
            }
        }
    }

    private func quickAction(title: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 8) {
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(AppTheme.brand)
                    .frame(width: 40, height: 40)
                    .background(AppTheme.brand.opacity(0.12))
                    .clipShape(Circle())
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .background(AppTheme.card)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(Color.primary.opacity(0.05), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private var kpiGrid: some View {
        LazyVGrid(
            columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)],
            spacing: 12
        ) {
            NavigationLink {
                DashboardDetailView(kind: .todayPayments)
            } label: {
                StatCard(
                    title: "Incasso oggi",
                    value: todayRevenue.euro,
                    subtitle: "\(todayPayments.count) pagamenti",
                    icon: "eurosign.circle",
                    tint: AppTheme.success,
                    showsChevron: true
                )
            }
            .buttonStyle(.plain)

            NavigationLink {
                DashboardDetailView(kind: .todayCheckIns)
            } label: {
                StatCard(
                    title: "Ingressi oggi",
                    value: "\(todayCheckIns.count)",
                    subtitle: "Registrati in reception",
                    icon: "checkmark.circle",
                    tint: AppTheme.info,
                    showsChevron: true
                )
            }
            .buttonStyle(.plain)

            NavigationLink {
                DashboardDetailView(kind: .activeMemberships)
            } label: {
                StatCard(
                    title: "Abbonamenti attivi",
                    value: "\(activeMemberships.count)",
                    subtitle: "In tutte le sedi",
                    icon: "person.2",
                    tint: AppTheme.brand,
                    showsChevron: true
                )
            }
            .buttonStyle(.plain)

            NavigationLink {
                DashboardDetailView(kind: .expiringMemberships)
            } label: {
                StatCard(
                    title: "In scadenza",
                    value: "\(expiringMemberships.count)",
                    subtitle: "Entro \(app.leadDays) giorni",
                    icon: "clock.badge.exclamationmark",
                    tint: AppTheme.warning,
                    showsChevron: true
                )
            }
            .buttonStyle(.plain)
        }
    }

    private var alertsCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Avvisi")
                        .font(.headline)
                    Spacer()
                    if !alertItems.isEmpty {
                        Text("\(alertItems.count)")
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(AppTheme.danger)
                            .clipShape(Capsule())
                    }
                }

                if alertItems.isEmpty {
                    Text("Nessuna scadenza o criticità nei prossimi giorni.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(alertItems.prefix(5)) { item in
                        if let member = item.member {
                            NavigationLink {
                                MemberDetailView(member: member)
                            } label: {
                                alertRow(item)
                            }
                            .buttonStyle(.plain)
                        } else {
                            alertRow(item)
                        }
                    }
                }
            }
        }
    }

    private func alertRow(_ item: AlertItem) -> some View {
        HStack(spacing: 10) {
            Image(systemName: item.icon)
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(item.color)
                .frame(width: 30, height: 30)
                .background(item.color.opacity(0.12))
                .clipShape(Circle())
            VStack(alignment: .leading, spacing: 2) {
                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Text(item.subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
    }

    private var revenueCard: some View {
        NavigationLink {
            DashboardDetailView(kind: .sevenDayPayments)
        } label: {
            AppCard {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 6) {
                        Text("Incassi ultimi 7 giorni")
                            .font(.headline)
                        Spacer()
                        Text(sevenDayRevenue.euro)
                            .font(.subheadline.weight(.bold))
                            .foregroundStyle(AppTheme.brand)
                        Image(systemName: "chevron.right")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(.tertiary)
                    }

                    Chart(sevenDayData) { item in
                        BarMark(
                            x: .value("Giorno", item.date, unit: .day),
                            y: .value("Incasso", item.amount)
                        )
                        .foregroundStyle(AppTheme.brand.gradient)
                        .cornerRadius(4)
                    }
                    .frame(height: 160)
                    .chartXAxis {
                        AxisMarks(values: .stride(by: .day)) { _ in
                            AxisValueLabel(format: .dateTime.day().month())
                        }
                    }
                    .chartYAxis {
                        AxisMarks(position: .leading) { _ in
                            AxisGridLine()
                            AxisTick()
                        }
                    }
                }
            }
        }
        .buttonStyle(.plain)
    }

    private var sessionsCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Corsi di oggi")
                        .font(.headline)
                    Spacer()
                    Text("\(todaySessions.count)")
                        .font(.caption.weight(.bold))
                        .foregroundStyle(AppTheme.brand)
                }

                if todaySessions.isEmpty {
                    Text("Nessuna lezione in programma oggi.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(todaySessions) { session in
                        NavigationLink {
                            SessionDetailView(session: session)
                        } label: {
                            HStack(spacing: 12) {
                                VStack(spacing: 1) {
                                    Text(session.startDate.shortTime)
                                        .font(.subheadline.weight(.bold))
                                    Text(session.endDate.shortTime)
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                                .frame(width: 46)
                                Rectangle()
                                    .fill(AppTheme.color(hex: session.course?.colorHex ?? "#0E7C6B"))
                                    .frame(width: 3)
                                    .clipShape(Capsule())
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(session.title)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(.primary)
                                    Text("\(session.room?.name ?? "Sala") · \(session.instructor?.fullName ?? "Istruttore")")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                StatusBadge(
                                    text: session.occupancyText,
                                    color: session.isFull ? AppTheme.danger : AppTheme.success
                                )
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    // MARK: - Data

    private var todayPayments: [Payment] {
        let calendar = Calendar.current
        return payments.filter { payment in
            guard calendar.isDateInToday(payment.date) else { return false }
            return matches(locationID: payment.locationID)
        }
    }

    private var todayRevenue: Double {
        todayPayments.reduce(0) { $0 + $1.amount }
    }

    private var todayCheckIns: [CheckIn] {
        CheckInService.checkInsToday(checkIns, locationID: selectedLocationID)
    }

    private var activeMemberships: [Membership] {
        memberships.filter { membership in
            guard membership.isUsable else { return false }
            if let selectedLocationID {
                return membership.isValid(for: selectedLocationID)
            }
            return true
        }
    }

    private var expiringMemberships: [Membership] {
        SubscriptionService.expiring(
            memberships: memberships,
            withinDays: app.leadDays,
            locationID: selectedLocationID
        )
    }

    private var lowCreditMemberships: [Membership] {
        memberships.filter { membership in
            guard membership.isUsable, membership.plan?.type == .credits else { return false }
            guard membership.creditsRemaining <= app.lowCreditThreshold else { return false }
            if let selectedLocationID {
                return membership.isValid(for: selectedLocationID)
            }
            return true
        }
    }

    private var alertItems: [AlertItem] {
        var items: [AlertItem] = []
        var seen = Set<UUID>()

        for membership in expiringMemberships {
            guard !seen.contains(membership.id) else { continue }
            seen.insert(membership.id)
            items.append(
                AlertItem(
                    id: membership.id,
                    member: membership.member,
                    title: membership.member?.fullName ?? "Iscritto",
                    subtitle: "\(membership.planName) · \(membership.expiryDescription)",
                    color: AppTheme.warning,
                    icon: "clock.badge.exclamationmark"
                )
            )
        }

        for membership in lowCreditMemberships {
            guard !seen.contains(membership.id) else { continue }
            seen.insert(membership.id)
            items.append(
                AlertItem(
                    id: membership.id,
                    member: membership.member,
                    title: membership.member?.fullName ?? "Iscritto",
                    subtitle: "\(membership.planName) · \(membership.creditsRemaining) ingressi residui",
                    color: AppTheme.info,
                    icon: "ticket"
                )
            )
        }
        return items
    }

    private var sevenDayData: [DailyRevenue] {
        ReportingService.dailyRevenue(payments: payments, days: 7, locationID: selectedLocationID)
    }

    private var sevenDayRevenue: Double {
        sevenDayData.reduce(0) { $0 + $1.amount }
    }

    private var todaySessions: [CourseSession] {
        let calendar = Calendar.current
        return sessions
            .filter { session in
                guard calendar.isDateInToday(session.startDate), !session.isCancelled else { return false }
                return matches(locationID: session.course?.location?.id)
            }
            .sorted { $0.startDate < $1.startDate }
    }

    private func matches(locationID: UUID?) -> Bool {
        guard let selectedLocationID else { return true }
        return locationID == selectedLocationID
    }

    private struct AlertItem: Identifiable {
        let id: UUID
        let member: Member?
        let title: String
        let subtitle: String
        let color: Color
        let icon: String
    }
}

import SwiftUI
import SwiftData
import Charts

enum ReportPeriod: String, CaseIterable, Identifiable {
    case today
    case week
    case month
    case year
    case custom

    var id: String { rawValue }

    var title: String {
        switch self {
        case .today: return "Oggi"
        case .week: return "7 giorni"
        case .month: return "Mese"
        case .year: return "Anno"
        case .custom: return "Personalizzato"
        }
    }
}

struct ReportsView: View {
    @EnvironmentObject private var app: AppState
    @Query private var payments: [Payment]
    @Query private var checkIns: [CheckIn]
    @Query private var members: [Member]
    @Query(sort: \Location.name) private var locations: [Location]
    @Query private var sessions: [CourseSession]

    @State private var period: ReportPeriod = .month
    @State private var customFrom = Calendar.current.date(byAdding: .day, value: -30, to: .now) ?? .now
    @State private var customTo = Date.now
    @State private var shareURL: URL?
    @State private var errorMessage: String?

    private var calendar: Calendar { Calendar.current }

    private var range: (from: Date, to: Date) {
        let today = calendar.startOfDay(for: .now)
        let endExclusive = calendar.date(byAdding: .day, value: 1, to: today) ?? today
        switch period {
        case .today:
            return (today, endExclusive)
        case .week:
            return (calendar.date(byAdding: .day, value: -6, to: today) ?? today, endExclusive)
        case .month:
            let start = calendar.date(from: calendar.dateComponents([.year, .month], from: today)) ?? today
            return (start, endExclusive)
        case .year:
            let start = calendar.date(from: calendar.dateComponents([.year], from: today)) ?? today
            return (start, endExclusive)
        case .custom:
            let start = customFrom.startOfDay
            let end = calendar.date(byAdding: .day, value: 1, to: customTo.startOfDay) ?? customTo
            return (start, max(start, end))
        }
    }

    private var locationFilter: UUID? { app.selectedLocationID }

    private var rangePayments: [Payment] {
        ReportingService.filtered(payments, from: range.from, to: range.to, locationID: locationFilter)
    }

    private var totalRevenue: Double {
        rangePayments.reduce(0) { $0 + $1.amount }
    }

    private var totalEntries: Int {
        ReportingService.entryCount(checkIns: checkIns, from: range.from, to: range.to, locationID: locationFilter)
    }

    private var averageTicket: Double {
        ReportingService.averageTicket(payments: payments, from: range.from, to: range.to, locationID: locationFilter)
    }

    private var newMembersCount: Int {
        members.filter { $0.createdAt >= range.from && $0.createdAt < range.to }.count
    }

    private var membershipsSold: Int {
        rangePayments.filter { $0.kind == "membership" }.count
    }

    private var singleEntriesSold: Int {
        rangePayments.filter { $0.kind == "singleEntry" }.count
    }

    private var methodTotals: [MethodTotal] {
        ReportingService.methodTotals(payments: payments, from: range.from, to: range.to, locationID: locationFilter)
    }

    private var locationTotals: [LocationRevenue] {
        ReportingService.locationTotals(
            payments: payments,
            locations: locations.filter { location in
                guard let locationFilter else { return true }
                return location.id == locationFilter
            },
            from: range.from,
            to: range.to
        )
    }

    private var occupancyRows: [OccupancyRow] {
        let filteredSessions = sessions.filter { session in
            guard let locationFilter else { return true }
            return session.course?.location?.id == locationFilter
        }
        return ReportingService.occupancy(sessions: filteredSessions, from: range.from, to: range.to)
    }

    private var weeklyData: [DailyRevenue] {
        ReportingService.dailyRevenue(payments: payments, days: 7, locationID: locationFilter)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                periodSelector
                kpiGrid
                weeklyCard
                methodCard
                locationCard
                occupancyCard
                exportCard
            }
            .padding(16)
        }
        .background(AppTheme.background)
        .navigationTitle("Report e incassi")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                LocationPickerMenu()
            }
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
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) { errorMessage = nil }
        } message: {
            Text(errorMessage ?? "")
        }
    }

    private var periodSelector: some View {
        VStack(alignment: .leading, spacing: 10) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ReportPeriod.allCases) { item in
                        FilterChip(title: item.title, isSelected: period == item) {
                            period = item
                        }
                    }
                }
            }
            if period == .custom {
                HStack(spacing: 10) {
                    DatePicker("Da", selection: $customFrom, displayedComponents: .date)
                    DatePicker("A", selection: $customTo, displayedComponents: .date)
                }
                .font(.caption)
                .padding(12)
                .background(AppTheme.card)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            Text("Periodo: \(range.from.shortDate) – \(calendar.date(byAdding: .day, value: -1, to: range.to)?.shortDate ?? range.to.shortDate)")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    private var kpiGrid: some View {
        LazyVGrid(
            columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)],
            spacing: 12
        ) {
            StatCard(title: "Incasso totale", value: totalRevenue.euro, subtitle: "\(rangePayments.count) pagamenti", icon: "eurosign.circle", tint: AppTheme.success)
            StatCard(title: "Ingressi", value: "\(totalEntries)", subtitle: "Registrati nel periodo", icon: "checkmark.circle", tint: AppTheme.info)
            StatCard(title: "Abbonamenti venduti", value: "\(membershipsSold)", subtitle: "\(singleEntriesSold) ingressi singoli", icon: "creditcard", tint: AppTheme.brand)
            StatCard(title: "Ticket medio", value: averageTicket.euro, subtitle: "\(newMembersCount) nuovi iscritti", icon: "chart.line.uptrend.xyaxis", tint: AppTheme.warning)
        }
    }

    private var weeklyCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Andamento ultimi 7 giorni")
                        .font(.headline)
                    Spacer()
                    Text(weeklyData.reduce(0) { $0 + $1.amount }.euro)
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(AppTheme.brand)
                }
                Chart(weeklyData) { item in
                    BarMark(
                        x: .value("Giorno", item.date, unit: .day),
                        y: .value("Incasso", item.amount)
                    )
                    .foregroundStyle(AppTheme.brand.gradient)
                    .cornerRadius(4)
                }
                .frame(height: 150)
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

    private var methodCard: some View {
        let maxAmount = max(methodTotals.map(\.amount).max() ?? 0, 1)
        return AppCard {
            VStack(alignment: .leading, spacing: 14) {
                Text("Incassi per metodo")
                    .font(.headline)
                if methodTotals.isEmpty {
                    Text("Nessun incasso nel periodo selezionato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(methodTotals) { item in
                        VStack(alignment: .leading, spacing: 6) {
                            HStack(spacing: 8) {
                                Image(systemName: item.method.icon)
                                    .foregroundStyle(item.method.tint)
                                    .frame(width: 22)
                                Text(item.method.title)
                                    .font(.subheadline.weight(.semibold))
                                Text("· \(item.count)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                Spacer()
                                Text(item.amount.euro)
                                    .font(.subheadline.weight(.bold))
                            }
                            GeometryReader { geometry in
                                ZStack(alignment: .leading) {
                                    Capsule()
                                        .fill(Color.primary.opacity(0.06))
                                    Capsule()
                                        .fill(item.method.tint)
                                        .frame(width: max(6, geometry.size.width * CGFloat(item.amount / maxAmount)))
                                }
                            }
                            .frame(height: 7)
                        }
                    }
                }
            }
        }
    }

    private var locationCard: some View {
        let maxAmount = max(locationTotals.map(\.amount).max() ?? 0, 1)
        return AppCard {
            VStack(alignment: .leading, spacing: 14) {
                Text("Incassi per sede")
                    .font(.headline)
                if locationTotals.isEmpty {
                    Text("Nessun incasso nel periodo selezionato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(locationTotals) { item in
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(item.name)
                                    .font(.subheadline.weight(.semibold))
                                Text("· \(item.count) pagamenti")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                Spacer()
                                Text(item.amount.euro)
                                    .font(.subheadline.weight(.bold))
                            }
                            GeometryReader { geometry in
                                ZStack(alignment: .leading) {
                                    Capsule()
                                        .fill(Color.primary.opacity(0.06))
                                    Capsule()
                                        .fill(AppTheme.brand)
                                        .frame(width: max(6, geometry.size.width * CGFloat(item.amount / maxAmount)))
                                }
                            }
                            .frame(height: 7)
                        }
                    }
                }
            }
        }
    }

    private var occupancyCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("Occupazione corsi")
                        .font(.headline)
                    Spacer()
                    if !occupancyRows.isEmpty {
                        Text("Media \(averageOccupancyPercent)%")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(AppTheme.brand)
                    }
                }
                if occupancyRows.isEmpty {
                    Text("Nessuna lezione nel periodo selezionato.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(occupancyRows.prefix(10)) { row in
                        HStack(spacing: 10) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(row.name)
                                    .font(.subheadline.weight(.semibold))
                                    .lineLimit(1)
                                Text("\(row.booked)/\(row.capacity) prenotati")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            StatusBadge(
                                text: "\(Int(row.rate * 100))%",
                                color: row.rate >= 0.85 ? AppTheme.danger : (row.rate >= 0.5 ? AppTheme.success : AppTheme.warning)
                            )
                        }
                    }
                    if occupancyRows.count > 10 {
                        Text("Mostrate le prime 10 lezioni del periodo.")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
    }

    private var averageOccupancyPercent: Int {
        guard !occupancyRows.isEmpty else { return 0 }
        let total = occupancyRows.reduce(0.0) { $0 + $1.rate }
        return Int((total / Double(occupancyRows.count)) * 100)
    }

    private var exportCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 12) {
                Text("Esporta")
                    .font(.headline)
                Text("Esporta i movimenti del periodo selezionato per il commercialista o salva un report riepilogativo.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                HStack(spacing: 10) {
                    Button {
                        exportCSV()
                    } label: {
                        Label("CSV incassi", systemImage: "tablecells")
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                    }
                    .buttonStyle(SecondaryButtonStyle())

                    Button {
                        exportPDF()
                    } label: {
                        Label("Report PDF", systemImage: "doc.richtext")
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                    }
                    .buttonStyle(SecondaryButtonStyle())
                }
            }
        }
    }

    private func exportCSV() {
        let csv = ReceiptService.paymentsCSV(payments: rangePayments, members: members, locations: locations)
        let name = "incassi-\(range.from.shortDate.replacingOccurrences(of: "/", with: "-"))"
        if let url = ReceiptService.temporaryFile(data: Data(csv.utf8), name: name, ext: "csv") {
            shareURL = url
        } else {
            errorMessage = "Impossibile creare il file CSV."
        }
    }

    private func exportPDF() {
        let data = ReceiptService.reportPDF(
            businessName: app.displayBusinessName,
            from: range.from,
            to: calendar.date(byAdding: .day, value: -1, to: range.to) ?? range.to,
            total: totalRevenue,
            entries: totalEntries,
            average: averageTicket,
            methodTotals: methodTotals,
            locationTotals: locationTotals
        )
        if let url = ReceiptService.temporaryFile(data: data, name: "report-incassi", ext: "pdf") {
            shareURL = url
        } else {
            errorMessage = "Impossibile creare il report PDF."
        }
    }
}

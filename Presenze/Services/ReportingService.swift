import Foundation

struct DailyRevenue: Identifiable {
    let id = UUID()
    let date: Date
    let amount: Double
}

struct MethodTotal: Identifiable {
    var id: String { method.rawValue }
    let method: PaymentMethod
    let amount: Double
    let count: Int
}

struct LocationRevenue: Identifiable {
    var id: UUID
    let name: String
    let amount: Double
    let count: Int
}

struct OccupancyRow: Identifiable {
    var id: UUID
    let name: String
    let booked: Int
    let capacity: Int

    var rate: Double {
        capacity > 0 ? Double(booked) / Double(capacity) : 0
    }
}

struct ReportingService {
    static func filtered(
        _ payments: [Payment],
        from: Date,
        to: Date,
        locationID: UUID?
    ) -> [Payment] {
        payments.filter { payment in
            guard payment.date >= from && payment.date < to else { return false }
            if let locationID {
                return payment.locationID == locationID
            }
            return true
        }
    }

    static func total(
        _ payments: [Payment],
        from: Date,
        to: Date,
        locationID: UUID?
    ) -> Double {
        filtered(payments, from: from, to: to, locationID: locationID)
            .reduce(0) { $0 + $1.amount }
    }

    static func dailyRevenue(
        payments: [Payment],
        days: Int,
        locationID: UUID?,
        endingOn endDate: Date = .now
    ) -> [DailyRevenue] {
        let calendar = Calendar.current
        let endDay = calendar.startOfDay(for: endDate)
        var results: [DailyRevenue] = []

        for offset in stride(from: days - 1, through: 0, by: -1) {
            guard let day = calendar.date(byAdding: .day, value: -offset, to: endDay) else { continue }
            let next = calendar.date(byAdding: .day, value: 1, to: day) ?? day
            let amount = filtered(payments, from: day, to: next, locationID: locationID)
                .reduce(0) { $0 + $1.amount }
            results.append(DailyRevenue(date: day, amount: amount))
        }
        return results
    }

    static func methodTotals(
        payments: [Payment],
        from: Date,
        to: Date,
        locationID: UUID?
    ) -> [MethodTotal] {
        let filteredPayments = filtered(payments, from: from, to: to, locationID: locationID)
        return PaymentMethod.allCases.compactMap { method in
            let matching = filteredPayments.filter { $0.method == method }
            guard !matching.isEmpty else { return nil }
            return MethodTotal(
                method: method,
                amount: matching.reduce(0) { $0 + $1.amount },
                count: matching.count
            )
        }
        .sorted { $0.amount > $1.amount }
    }

    static func locationTotals(
        payments: [Payment],
        locations: [Location],
        from: Date,
        to: Date
    ) -> [LocationRevenue] {
        locations.compactMap { location in
            let matching = filtered(payments, from: from, to: to, locationID: location.id)
            guard !matching.isEmpty else { return nil }
            return LocationRevenue(
                id: location.id,
                name: location.name,
                amount: matching.reduce(0) { $0 + $1.amount },
                count: matching.count
            )
        }
        .sorted { $0.amount > $1.amount }
    }

    static func entryCount(
        checkIns: [CheckIn],
        from: Date,
        to: Date,
        locationID: UUID?
    ) -> Int {
        checkIns.filter { checkIn in
            guard checkIn.date >= from && checkIn.date < to else { return false }
            if let locationID {
                return checkIn.locationID == locationID
            }
            return true
        }.count
    }

    static func occupancy(sessions: [CourseSession], from: Date, to: Date) -> [OccupancyRow] {
        sessions
            .filter { !$0.isCancelled && $0.startDate >= from && $0.startDate < to }
            .sorted { $0.startDate < $1.startDate }
            .map { session in
                OccupancyRow(
                    id: session.id,
                    name: "\(session.title) · \(session.startDate.dayMonth) \(session.startDate.shortTime)",
                    booked: session.confirmedBookings.count,
                    capacity: session.effectiveCapacity
                )
            }
    }

    static func averageTicket(
        payments: [Payment],
        from: Date,
        to: Date,
        locationID: UUID?
    ) -> Double {
        let matching = filtered(payments, from: from, to: to, locationID: locationID)
        guard !matching.isEmpty else { return 0 }
        return matching.reduce(0) { $0 + $1.amount } / Double(matching.count)
    }
}

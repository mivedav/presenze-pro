import Foundation
import UserNotifications

final class NotificationService {
    static let shared = NotificationService()
    private let center = UNUserNotificationCenter.current()

    private init() {}

    func requestAuthorization() async -> Bool {
        do {
            return try await center.requestAuthorization(options: [.alert, .sound, .badge])
        } catch {
            return false
        }
    }

    func scheduleAll(memberships: [Membership], leadDays: Int, lowCreditsThreshold: Int) {
        Task {
            let pending = await center.pendingNotificationRequests()
            let identifiers = pending.map(\.identifier).filter { $0.hasPrefix("presenze.") }
            center.removePendingNotificationRequests(withIdentifiers: identifiers)

            let calendar = Calendar.current
            let now = Date.now

            for membership in memberships {
                guard membership.isUsable, let memberName = membership.member?.fullName else { continue }

                if let endDate = membership.endDate {
                    let leadOptions = Set([leadDays, 7, 1, 0].filter { $0 >= 0 })
                    for lead in leadOptions {
                        guard let fireDay = calendar.date(byAdding: .day, value: -lead, to: endDate) else { continue }
                        var components = calendar.dateComponents([.year, .month, .day], from: fireDay)
                        components.hour = 9
                        components.minute = 0
                        guard let fireDate = calendar.date(from: components), fireDate > now else { continue }

                        let body: String
                        if lead == 0 {
                            body = "L'abbonamento di \(memberName) scade oggi."
                        } else if lead == 1 {
                            body = "L'abbonamento di \(memberName) scade domani."
                        } else {
                            body = "L'abbonamento di \(memberName) scade tra \(lead) giorni."
                        }
                        add(
                            title: "Abbonamento in scadenza",
                            body: body,
                            fireDate: fireDate,
                            identifier: "presenze.expiry.\(membership.id.uuidString).\(lead)"
                        )
                    }
                }

                if membership.plan?.type == .credits,
                   membership.creditsRemaining <= lowCreditsThreshold {
                    let fireDate = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: now))
                        .flatMap { calendar.date(bySettingHour: 9, minute: 0, second: 0, of: $0) }
                    if let fireDate {
                        add(
                            title: "Crediti in esaurimento",
                            body: "\(memberName) ha \(membership.creditsRemaining) ingressi residui.",
                            fireDate: fireDate,
                            identifier: "presenze.credits.\(membership.id.uuidString)"
                        )
                    }
                }
            }
        }
    }

    func cancelAll() {
        center.removeAllPendingNotificationRequests()
    }

    private func add(title: String, body: String, fireDate: Date, identifier: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default

        let calendar = Calendar.current
        let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fireDate)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        let request = UNNotificationRequest(identifier: identifier, content: content, trigger: trigger)
        center.add(request)
    }
}

import SwiftUI
import SwiftData

@main
struct PresenzeApp: App {
    @StateObject private var app = AppState()
    private let container: ModelContainer

    init() {
        let schema = Schema([
            Location.self,
            Room.self,
            Member.self,
            MembershipPlan.self,
            Membership.self,
            CheckIn.self,
            Payment.self,
            Course.self,
            CourseSession.self,
            Booking.self,
            Instructor.self,
            StaffUser.self,
            AuditLog.self
        ])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: false)
        do {
            container = try ModelContainer(for: schema, configurations: [configuration])
        } catch {
            fatalError("Impossibile inizializzare il database: \(error)")
        }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(app)
        }
        .modelContainer(container)
    }
}

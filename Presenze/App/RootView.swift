import SwiftUI
import SwiftData

struct RootView: View {
    @EnvironmentObject private var app: AppState
    @Environment(\.modelContext) private var context
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ZStack(alignment: .top) {
            Group {
                if !app.onboardingCompleted {
                    OnboardingView()
                } else if app.isLocked {
                    LockView()
                } else {
                    MainTabView()
                }
            }
            ToastOverlay()
        }
        .task {
            seedIfNeeded()
        }
        .onChange(of: app.onboardingCompleted) { _, completed in
            if completed { seedIfNeeded() }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background {
                app.lockIfNeeded()
            } else if phase == .active {
                scheduleNotifications()
            }
        }
        .onAppear {
            if app.onboardingCompleted {
                app.lockIfNeeded()
            }
        }
    }

    private func seedIfNeeded() {
        SeedData.seedIfNeeded(context: context, app: app)
        scheduleNotifications()
    }

    private func scheduleNotifications() {
        guard app.notificationsEnabled else { return }
        let descriptor = FetchDescriptor<Membership>()
        let memberships = (try? context.fetch(descriptor)) ?? []
        NotificationService.shared.scheduleAll(
            memberships: memberships,
            leadDays: app.leadDays,
            lowCreditsThreshold: app.lowCreditThreshold
        )
    }
}

struct MainTabView: View {
    @State private var selection = 0

    var body: some View {
        TabView(selection: $selection) {
            DashboardView()
                .tabItem { Label("Dashboard", systemImage: "chart.bar.xaxis") }
                .tag(0)
            CheckInView()
                .tabItem { Label("Check-in", systemImage: "checkmark.circle") }
                .tag(1)
            CalendarView()
                .tabItem { Label("Calendario", systemImage: "calendar") }
                .tag(2)
            MembersView()
                .tabItem { Label("Iscritti", systemImage: "person.2") }
                .tag(3)
            MoreView()
                .tabItem { Label("Altro", systemImage: "ellipsis.circle") }
                .tag(4)
        }
        .tint(AppTheme.brand)
    }
}

struct MoreView: View {
    var body: some View {
        NavigationStack {
            List {
                Section("Gestione") {
                    NavigationLink {
                        ReportsView()
                    } label: {
                        Label("Report e incassi", systemImage: "chart.pie")
                    }
                    NavigationLink {
                        MembershipsView()
                    } label: {
                        Label("Abbonamenti", systemImage: "creditcard")
                    }
                    NavigationLink {
                        PlansView()
                    } label: {
                        Label("Listino e piani", systemImage: "list.bullet.rectangle")
                    }
                }
                Section("Corsi") {
                    NavigationLink {
                        CoursesView()
                    } label: {
                        Label("Corsi", systemImage: "figure.run")
                    }
                    NavigationLink {
                        InstructorsView()
                    } label: {
                        Label("Istruttori", systemImage: "person.crop.rectangle")
                    }
                }
                Section("Attività") {
                    NavigationLink {
                        SettingsView()
                    } label: {
                        Label("Impostazioni", systemImage: "gearshape")
                    }
                }
            }
            .navigationTitle("Altro")
        }
    }
}

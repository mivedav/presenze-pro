import Foundation
import SwiftUI
import CryptoKit

enum ToastStyle {
    case success
    case error
    case info

    var color: Color {
        switch self {
        case .success: return AppTheme.success
        case .error: return AppTheme.danger
        case .info: return AppTheme.info
        }
    }

    var icon: String {
        switch self {
        case .success: return "checkmark.circle.fill"
        case .error: return "exclamationmark.triangle.fill"
        case .info: return "info.circle.fill"
        }
    }
}

struct ToastMessage: Identifiable, Equatable {
    let id = UUID()
    let text: String
    let style: ToastStyle
}

final class AppState: ObservableObject {
    private enum Keys {
        static let businessName = "app.businessName"
        static let operatorName = "app.operatorName"
        static let onboarding = "app.onboardingCompleted"
        static let demoData = "app.demoDataEnabled"
        static let demoSeedDone = "app.demoSeedDone"
        static let appLock = "app.appLockEnabled"
        static let biometric = "app.biometricEnabled"
        static let notifications = "app.notificationsEnabled"
        static let leadDays = "app.leadDays"
        static let lowCredits = "app.lowCreditThreshold"
        static let blockDuplicates = "app.blockDuplicateCheckIn"
        static let selectedLocation = "app.selectedLocationID"
        static let pinHash = "app.pinHash"
    }

    private let defaults: UserDefaults

    @Published var businessName: String { didSet { defaults.set(businessName, forKey: Keys.businessName) } }
    @Published var operatorName: String { didSet { defaults.set(operatorName, forKey: Keys.operatorName) } }
    @Published var onboardingCompleted: Bool { didSet { defaults.set(onboardingCompleted, forKey: Keys.onboarding) } }
    @Published var demoDataEnabled: Bool { didSet { defaults.set(demoDataEnabled, forKey: Keys.demoData) } }
    @Published var demoSeedDone: Bool { didSet { defaults.set(demoSeedDone, forKey: Keys.demoSeedDone) } }
    @Published var appLockEnabled: Bool { didSet { defaults.set(appLockEnabled, forKey: Keys.appLock) } }
    @Published var biometricEnabled: Bool { didSet { defaults.set(biometricEnabled, forKey: Keys.biometric) } }
    @Published var notificationsEnabled: Bool { didSet { defaults.set(notificationsEnabled, forKey: Keys.notifications) } }
    @Published var leadDays: Int { didSet { defaults.set(leadDays, forKey: Keys.leadDays) } }
    @Published var lowCreditThreshold: Int { didSet { defaults.set(lowCreditThreshold, forKey: Keys.lowCredits) } }
    @Published var blockDuplicateCheckIn: Bool { didSet { defaults.set(blockDuplicateCheckIn, forKey: Keys.blockDuplicates) } }
    @Published var selectedLocationID: UUID? {
        didSet {
            if let selectedLocationID {
                defaults.set(selectedLocationID.uuidString, forKey: Keys.selectedLocation)
            } else {
                defaults.removeObject(forKey: Keys.selectedLocation)
            }
        }
    }

    @Published var hasPin: Bool
    @Published var isLocked: Bool = false
    @Published var toast: ToastMessage?

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        self.businessName = defaults.string(forKey: Keys.businessName) ?? ""
        let storedOperator = defaults.string(forKey: Keys.operatorName) ?? ""
        self.operatorName = storedOperator.isEmpty ? "Titolare" : storedOperator
        self.onboardingCompleted = defaults.bool(forKey: Keys.onboarding)
        self.demoDataEnabled = defaults.bool(forKey: Keys.demoData)
        self.demoSeedDone = defaults.bool(forKey: Keys.demoSeedDone)
        self.appLockEnabled = defaults.bool(forKey: Keys.appLock)
        self.biometricEnabled = defaults.bool(forKey: Keys.biometric)
        self.notificationsEnabled = defaults.bool(forKey: Keys.notifications)
        let storedLead = defaults.integer(forKey: Keys.leadDays)
        self.leadDays = storedLead == 0 ? 7 : storedLead
        let storedCredits = defaults.integer(forKey: Keys.lowCredits)
        self.lowCreditThreshold = storedCredits == 0 ? 2 : storedCredits
        self.blockDuplicateCheckIn = defaults.object(forKey: Keys.blockDuplicates) == nil
            ? true
            : defaults.bool(forKey: Keys.blockDuplicates)
        self.selectedLocationID = defaults.string(forKey: Keys.selectedLocation)
            .flatMap { UUID(uuidString: $0) }
        self.hasPin = KeychainStore.get(Keys.pinHash) != nil
    }

    var displayBusinessName: String {
        businessName.trimmed.isEmpty ? "Presenze Pro" : businessName
    }

    func completeOnboarding() {
        onboardingCompleted = true
        isLocked = false
    }

    func setPin(_ pin: String) {
        KeychainStore.set(Self.hash(pin), for: Keys.pinHash)
        hasPin = true
    }

    func verifyPin(_ pin: String) -> Bool {
        guard let stored = KeychainStore.get(Keys.pinHash) else { return false }
        return stored == Self.hash(pin)
    }

    func removePin() {
        KeychainStore.delete(Keys.pinHash)
        hasPin = false
    }

    func lockIfNeeded() {
        if appLockEnabled && onboardingCompleted {
            isLocked = true
        }
    }

    func showToast(_ text: String, style: ToastStyle = .success) {
        let message = ToastMessage(text: text, style: style)
        toast = message
        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 2_600_000_000)
            guard let self, self.toast?.id == message.id else { return }
            withAnimation(.easeInOut(duration: 0.2)) {
                self.toast = nil
            }
        }
    }

    static func hash(_ value: String) -> String {
        SHA256.hash(data: Data(value.utf8))
            .map { String(format: "%02x", $0) }
            .joined()
    }
}

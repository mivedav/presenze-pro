import SwiftUI
import UIKit

enum AppTheme {
    static let brand = Color(red: 0.06, green: 0.36, blue: 0.34)
    static let brandDark = Color(red: 0.04, green: 0.22, blue: 0.24)
    static let accent = Color(red: 0.12, green: 0.72, blue: 0.64)
    static let background = Color(uiColor: .systemGroupedBackground)
    static let card = Color(uiColor: .secondarySystemGroupedBackground)
    static let warning = Color.orange
    static let danger = Color.red
    static let success = Color(red: 0.13, green: 0.58, blue: 0.38)
    static let info = Color(red: 0.15, green: 0.42, blue: 0.78)
    static let separator = Color(uiColor: .separator)

    static let palette: [String] = [
        "#0E7C6B", "#2563EB", "#9333EA", "#DB2777",
        "#EA580C", "#0891B2", "#65A30D", "#B45309"
    ]

    static func color(hex: String) -> Color {
        Color(hex: hex) ?? brand
    }
}

extension MembershipStatus {
    var color: Color {
        switch self {
        case .active: return AppTheme.success
        case .expiring: return AppTheme.warning
        case .expired: return AppTheme.danger
        case .exhausted: return AppTheme.info
        case .suspended: return Color.gray
        case .cancelled: return Color.gray
        }
    }
}

extension BookingStatus {
    var color: Color {
        switch self {
        case .confirmed: return AppTheme.success
        case .waitlist: return AppTheme.warning
        case .attended: return AppTheme.info
        case .cancelled: return Color.gray
        case .noShow: return AppTheme.danger
        }
    }
}

extension PaymentMethod {
    var tint: Color {
        switch self {
        case .cash: return AppTheme.success
        case .card: return AppTheme.info
        case .bankTransfer: return AppTheme.brand
        case .other: return Color.gray
        }
    }
}

extension CheckInKind {
    var tint: Color {
        switch self {
        case .membership: return AppTheme.brand
        case .singleEntry: return AppTheme.info
        case .course: return Color.purple
        }
    }
}

extension StaffRole {
    var tint: Color {
        switch self {
        case .owner: return Color.orange
        case .receptionist: return AppTheme.info
        case .instructor: return AppTheme.brand
        }
    }
}

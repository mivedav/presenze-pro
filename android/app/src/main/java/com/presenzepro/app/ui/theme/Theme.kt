package com.presenzepro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.presenzepro.app.domain.BookingStatus
import com.presenzepro.app.domain.CheckInKind
import com.presenzepro.app.domain.MembershipStatus
import com.presenzepro.app.domain.PaymentMethod
import com.presenzepro.app.domain.StaffRole

object AppTheme {
    val brand = Color(0xFF0F5C57)
    val brandDark = Color(0xFF0A383D)
    val accent = Color(0xFF1FB8A3)
    val background = Color(0xFFF3F5F6)
    val card = Color(0xFFFFFFFF)
    val warning = Color(0xFFF59E0B)
    val danger = Color(0xFFDC2626)
    val success = Color(0xFF219469)
    val info = Color(0xFF266BC7)
    val separator = Color(0xFFE2E8F0)
    val secondaryText = Color(0xFF64748B)

    val palette: List<String> = listOf(
        "#0E7C6B", "#2563EB", "#9333EA", "#DB2777",
        "#EA580C", "#0891B2", "#65A30D", "#B45309"
    )

    fun color(hex: String): Color = parseHexColor(hex) ?: brand
}

fun parseHexColor(hex: String): Color? {
    val cleaned = hex.trim().removePrefix("#")
    if (cleaned.length != 6) return null
    return try {
        val rgb = cleaned.toLong(16)
        Color(0xFF000000 or rgb)
    } catch (_: NumberFormatException) {
        null
    }
}

val MembershipStatus.tint: Color
    get() = when (this) {
        MembershipStatus.active -> AppTheme.success
        MembershipStatus.expiring -> AppTheme.warning
        MembershipStatus.expired -> AppTheme.danger
        MembershipStatus.exhausted -> AppTheme.info
        MembershipStatus.suspended, MembershipStatus.cancelled -> Color(0xFF9CA3AF)
    }

val BookingStatus.tint: Color
    get() = when (this) {
        BookingStatus.confirmed -> AppTheme.success
        BookingStatus.waitlist -> AppTheme.warning
        BookingStatus.attended -> AppTheme.info
        BookingStatus.cancelled -> Color(0xFF9CA3AF)
        BookingStatus.noShow -> AppTheme.danger
    }

val PaymentMethod.tint: Color
    get() = when (this) {
        PaymentMethod.cash -> AppTheme.success
        PaymentMethod.card -> AppTheme.info
        PaymentMethod.bankTransfer -> AppTheme.brand
        PaymentMethod.other -> Color(0xFF9CA3AF)
    }

val CheckInKind.tint: Color
    get() = when (this) {
        CheckInKind.membership -> AppTheme.brand
        CheckInKind.singleEntry -> AppTheme.info
        CheckInKind.course -> Color(0xFF9333EA)
    }

val StaffRole.tint: Color
    get() = when (this) {
        StaffRole.owner -> Color(0xFFF97316)
        StaffRole.receptionist -> AppTheme.info
        StaffRole.instructor -> AppTheme.brand
    }

private val LightColors = lightColorScheme(
    primary = AppTheme.brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F0EC),
    onPrimaryContainer = AppTheme.brandDark,
    secondary = AppTheme.accent,
    onSecondary = Color.White,
    background = AppTheme.background,
    onBackground = Color(0xFF0F172A),
    surface = AppTheme.card,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F3),
    onSurfaceVariant = AppTheme.secondaryText,
    outline = Color(0xFFCBD5E1),
    error = AppTheme.danger,
    onError = Color.White
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun PresenzeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}

val MonoTextStyle = TextStyle(fontFamily = FontFamily.Monospace)

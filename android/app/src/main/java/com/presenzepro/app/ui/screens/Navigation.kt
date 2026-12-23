package com.presenzepro.app.ui.screens

/** Schermate di dettaglio impilate sopra la scheda corrente. */
sealed interface Screen {
    data object Reports : Screen
    data object Memberships : Screen
    data object Plans : Screen
    data object Courses : Screen
    data object Instructors : Screen
    data object Settings : Screen
    data object Locations : Screen
    data object Staff : Screen
    data class MemberDetail(val memberId: String) : Screen
    data class SessionDetail(val sessionId: String) : Screen
}

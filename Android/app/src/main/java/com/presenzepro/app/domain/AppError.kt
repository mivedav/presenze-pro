package com.presenzepro.app.domain

/**
 * Errori applicativi con messaggi in italiano, equivalenti a quelli dell'app iOS.
 * Estende Exception così può essere lanciato con `throw` ed intercettato dai flussi coroutine.
 */
sealed class AppError(message: String) : Exception(message) {
    val userMessage: String get() = message ?: "Operazione non riuscita."

    data object MemberInactive : AppError("L'iscritto è sospeso o disattivato.")
    data object NoActiveMembership : AppError("Nessun abbonamento attivo. Vendi un ingresso singolo o un nuovo abbonamento.")
    data object MembershipExpired : AppError("L'abbonamento è scaduto.")
    data object NoCredits : AppError("Crediti esauriti per questo abbonamento.")
    data object WrongLocation : AppError("L'abbonamento non è valido in questa sede.")
    data object AlreadyCheckedIn : AppError("Ingresso già registrato oggi in questa sede.")
    data object MissingMember : AppError("Seleziona un iscritto.")
    data object MissingPlan : AppError("Seleziona un piano.")
    data object MissingLocation : AppError("Seleziona una sede.")

    data class Conflict(val detail: String) : AppError(detail)
    data class Generic(val detail: String) : AppError(detail)
}

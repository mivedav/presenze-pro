package com.presenzepro.app.domain

/**
 * Enumerazioni di dominio.
 * I nomi delle voci coincidono con i rawValue usati dall'app iOS e dal formato backup JSON
 * (es. "credits", "bankTransfer", "noShow"): NON rinominarli.
 */
@Suppress("EnumEntryName")
enum class PlanType(val title: String) {
    credits("A ingressi"),
    time("A tempo");

    val shortDescription: String
        get() = if (this == credits) "Numero di ingressi prestabilito" else "Accesso illimitato fino alla scadenza"
}

@Suppress("EnumEntryName")
enum class MembershipStatus(val title: String) {
    active("Attivo"),
    expiring("In scadenza"),
    expired("Scaduto"),
    exhausted("Esaurito"),
    suspended("Sospeso"),
    cancelled("Annullato")
}

@Suppress("EnumEntryName")
enum class PaymentMethod(val title: String) {
    cash("Contanti"),
    card("Carta"),
    bankTransfer("Bonifico"),
    other("Altro")
}

@Suppress("EnumEntryName")
enum class CheckInKind(val title: String) {
    membership("Abbonamento"),
    singleEntry("Ingresso singolo"),
    course("Corso")
}

@Suppress("EnumEntryName")
enum class BookingStatus(val title: String) {
    confirmed("Confermata"),
    waitlist("Lista d'attesa"),
    attended("Presente"),
    cancelled("Annullata"),
    noShow("Assente");

    val isActive: Boolean
        get() = this == confirmed || this == waitlist || this == attended
}

@Suppress("EnumEntryName")
enum class StaffRole(val title: String) {
    owner("Titolare"),
    receptionist("Reception"),
    instructor("Istruttore")
}

enum class ToastStyle { success, error, info }

/** Azioni tracciate nel registro attività. */
object AuditActions {
    const val CHECK_IN = "Ingresso"
    const val SINGLE_ENTRY = "Ingresso singolo"
    const val NEW_MEMBERSHIP = "Nuovo abbonamento"
    const val FREEZE = "Sospensione abbonamento"
    const val UNFREEZE = "Riattivazione abbonamento"
    const val CANCEL_MEMBERSHIP = "Annullamento abbonamento"
    const val DEMO_DATA = "Dati demo"
    const val BACKUP_IMPORT = "Ripristino backup"
    const val BACKUP_EXPORT = "Esportazione backup"
    const val CLEAR_DATA = "Azzeramento dati"
    const val EXCEL_IMPORT = "Importazione Excel"
}

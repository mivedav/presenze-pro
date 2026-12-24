package com.presenzepro.app.services

import com.presenzepro.app.app.AppInfo
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.fullAddress
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.kindDescription
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

object ReceiptService {

    /** Prossimo numero ricevuta progressivo per l'anno corrente: RIC-2026-0001. */
    suspend fun nextReceiptNumber(dao: AppDao, at: Long = now()): String {
        val year = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).year
        val payments = dao.payments()
        val count = payments.count { it.receiptNumber.contains("-$year-") } + 1
        return String.format(Locale.ITALY, "RIC-%d-%04d", year, count)
    }

    /** CSV (separatore ';', BOM UTF-8, fine riga CRLF) compatibile con l'export iOS. */
    fun paymentsCSV(
        payments: List<PaymentEntity>,
        members: List<MemberEntity>,
        locations: List<LocationEntity>
    ): String {
        val memberNames = members.associate { it.id to it.fullName }
        val locationNames = locations.associate { it.id to it.name }

        val rows = mutableListOf("Data;Ricevuta;Cliente;Sede;Descrizione;Metodo;Importo")
        for (payment in payments.sortedBy { it.date }) {
            val member = members.firstOrNull { it.id == payment.memberId }
            val memberName = member?.let { memberNames[it.id] ?: it.fullName }
                ?: (if (payment.note.isEmpty()) "Ospite" else payment.note)
            val locationName = payment.locationId?.let { locationNames[it] } ?: "—"
            val fields = listOf(
                "${payment.date.shortDate()} ${payment.date.shortTime()}",
                payment.receiptNumber,
                memberName,
                locationName,
                payment.kindDescription + (if (payment.note.isEmpty()) "" else " - ${payment.note}"),
                payment.method.title,
                String.format(Locale.ITALY, "%.2f", payment.amount)
            )
            rows.add(fields.joinToString(";") { escapeCSV(it) })
        }
        return "\uFEFF" + rows.joinToString("\r\n")
    }

    fun escapeCSV(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    /** Nome file sicuro per export/condivisione. */
    fun safeFileName(name: String, ext: String): String {
        val base = name.replace(" ", "-").lowercase(Locale.ITALY)
            .replace(Regex("[^a-z0-9._-]"), "")
            .ifEmpty { "presenze" }
        val suffix = java.util.UUID.randomUUID().toString().take(6)
        return "$base-$suffix.$ext"
    }

    /** Testo piano della ricevuta, usato anche nei test. */
    fun receiptText(
        payment: PaymentEntity,
        businessName: String,
        location: LocationEntity?,
        member: MemberEntity?
    ): List<Pair<String, String>> {
        val lines = mutableListOf<Pair<String, String>>()
        lines.add("business" to businessName)
        lines.add("title" to "Ricevuta di pagamento")
        lines.add("body" to "Numero: ${payment.receiptNumber}")
        lines.add("body" to "Data: ${payment.date.shortDate()} ${payment.date.shortTime()}")
        if (location != null) {
            lines.add("body" to "Sede: ${location.name}")
            if (location.fullAddress.isNotEmpty()) lines.add("small" to location.fullAddress)
        }
        lines.add("label" to "Cliente")
        lines.add("value" to (member?.fullName ?: payment.note.ifEmpty { "Ospite" }))
        lines.add("label" to "Descrizione")
        lines.add("value" to (payment.kindDescription + if (payment.note.isEmpty()) "" else " · ${payment.note}"))
        lines.add("label" to "Metodo di pagamento")
        lines.add("value" to payment.method.title)
        lines.add("label" to "Totale")
        lines.add("total" to payment.amount.euro())
        lines.add("small" to "Documento generato da ${AppInfo.NAME}.")
        lines.add("small" to "Ricevuta interna non valida ai fini fiscali.")
        return lines
    }
}

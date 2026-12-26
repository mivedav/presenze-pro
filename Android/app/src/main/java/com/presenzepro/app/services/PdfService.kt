package com.presenzepro.app.services

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.presenzepro.app.app.AppInfo
import com.presenzepro.app.core.euro
import com.presenzepro.app.core.now
import com.presenzepro.app.core.shortDate
import com.presenzepro.app.core.shortTime
import com.presenzepro.app.data.LocationEntity
import com.presenzepro.app.data.MemberEntity
import com.presenzepro.app.data.PaymentEntity
import com.presenzepro.app.domain.fullAddress
import com.presenzepro.app.domain.fullName
import com.presenzepro.app.domain.kindDescription
import java.io.ByteArrayOutputStream

/** Generazione PDF nativa (A4) per ricevute e report, senza librerie esterne. */
object PdfService {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val BRAND = 0xFF0E7C6B.toInt()
    private const val DARK = 0xFF4B5563.toInt()
    private const val GRAY = 0xFF6B7280.toInt()
    private const val LIGHT = 0xFFD1D5DB.toInt()

    private class Page(val canvas: Canvas, val paint: Paint) {
        var y: Float = MARGIN
        val contentWidth: Float get() = PAGE_WIDTH - MARGIN * 2

        fun text(
            value: String,
            size: Float,
            color: Int = Color.BLACK,
            bold: Boolean = false,
            monospace: Boolean = false,
            spacingAfter: Float = 10f
        ) {
            paint.color = color
            paint.textSize = size
            paint.typeface = when {
                monospace -> Typeface.MONOSPACE
                bold -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                else -> Typeface.DEFAULT
            }
            val lines = wrap(value, paint, contentWidth)
            for (line in lines) {
                if (y > PAGE_HEIGHT - MARGIN) return
                y += size
                canvas.drawText(line, MARGIN, y, paint)
                y += size * 0.32f
            }
            y += spacingAfter
        }

        fun divider() {
            paint.color = LIGHT
            paint.strokeWidth = 1f
            y += 6f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paint)
            y += 16f
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
            val result = mutableListOf<String>()
            for (paragraph in text.split("\n")) {
                if (paragraph.isEmpty()) {
                    result.add("")
                    continue
                }
                var current = ""
                for (word in paragraph.split(" ")) {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (paint.measureText(candidate) <= maxWidth) {
                        current = candidate
                    } else {
                        if (current.isNotEmpty()) result.add(current)
                        current = word
                        // Parola più lunga della riga: spezzala.
                        while (paint.measureText(current) > maxWidth && current.length > 1) {
                            var cut = current.length - 1
                            while (cut > 1 && paint.measureText(current.substring(0, cut)) > maxWidth) cut--
                            result.add(current.substring(0, cut))
                            current = current.substring(cut)
                        }
                    }
                }
                if (current.isNotEmpty()) result.add(current)
            }
            return result
        }
    }

    private inline fun render(block: (Page) -> Unit): ByteArray {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        block(Page(page.canvas, paint))
        document.finishPage(page)
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    fun receiptPDF(
        payment: PaymentEntity,
        businessName: String,
        location: LocationEntity?,
        member: MemberEntity?
    ): ByteArray = render { page ->
        page.text(businessName, 24f, BRAND, bold = true, spacingAfter = 4f)
        page.text("Ricevuta di pagamento", 15f, DARK, spacingAfter = 18f)
        page.text("Numero: ${payment.receiptNumber}", 14f, bold = true, spacingAfter = 4f)
        page.text("Data: ${payment.date.shortDate()} ${payment.date.shortTime()}", 13f, DARK, spacingAfter = 4f)
        if (location != null) {
            page.text("Sede: ${location.name}", 13f, DARK, spacingAfter = 4f)
            if (location.fullAddress.isNotEmpty()) {
                page.text(location.fullAddress, 12f, GRAY, spacingAfter = 4f)
            }
        }
        page.divider()
        page.text("Cliente", 13f, DARK, bold = true, spacingAfter = 4f)
        page.text(member?.fullName ?: payment.note.ifEmpty { "Ospite" }, 17f, spacingAfter = 16f)
        page.text("Descrizione", 13f, DARK, bold = true, spacingAfter = 4f)
        page.text(
            payment.kindDescription + if (payment.note.isEmpty()) "" else " · ${payment.note}",
            15f,
            spacingAfter = 16f
        )
        page.text("Metodo di pagamento", 13f, DARK, bold = true, spacingAfter = 4f)
        page.text(payment.method.title, 15f, spacingAfter = 22f)
        page.text("Totale", 14f, DARK, bold = true, spacingAfter = 4f)
        page.text(payment.amount.euro(), 28f, BRAND, bold = true, spacingAfter = 30f)
        page.y = PAGE_HEIGHT - MARGIN - 54f
        page.text("Documento generato da ${AppInfo.NAME}.", 10f, GRAY, spacingAfter = 4f)
        page.text("Ricevuta interna non valida ai fini fiscali.", 10f, GRAY)
    }

    fun reportPDF(
        businessName: String,
        from: Long,
        to: Long,
        total: Double,
        entries: Int,
        average: Double,
        methodTotals: List<MethodTotal>,
        locationTotals: List<LocationRevenue>
    ): ByteArray = render { page ->
        page.text(businessName, 24f, BRAND, bold = true, spacingAfter = 4f)
        page.text("Report incassi", 15f, DARK, spacingAfter = 4f)
        page.text("Periodo: ${from.shortDate()} – ${to.shortDate()}", 13f, DARK, spacingAfter = 20f)
        page.text("Totale incassato", 14f, DARK, bold = true, spacingAfter = 4f)
        page.text(total.euro(), 30f, BRAND, bold = true, spacingAfter = 14f)
        page.text("Ingressi registrati: $entries", 14f, spacingAfter = 6f)
        page.text("Ticket medio: ${average.euro()}", 14f, spacingAfter = 24f)

        page.text("Incassi per metodo", 16f, bold = true, spacingAfter = 10f)
        for (item in methodTotals) {
            page.text("${item.method.title} · ${item.count} pagamenti", 13f, DARK, spacingAfter = 2f)
            page.text(item.amount.euro(), 16f, spacingAfter = 10f)
        }
        page.y += 10f
        page.text("Incassi per sede", 16f, bold = true, spacingAfter = 10f)
        for (item in locationTotals) {
            page.text(item.name, 13f, DARK, spacingAfter = 2f)
            page.text("${item.amount.euro()} · ${item.count} pagamenti", 15f, spacingAfter = 10f)
        }
        page.text(
            "Report generato da ${AppInfo.NAME} il ${now().shortDate()} alle ${now().shortTime()}.",
            10f,
            GRAY,
            spacingAfter = 0f
        )
    }
}

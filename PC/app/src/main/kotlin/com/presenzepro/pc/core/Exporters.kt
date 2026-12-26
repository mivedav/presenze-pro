package com.presenzepro.pc.core

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object CsvExporter {
    private fun cell(value: String): String {
        val needsQuote = value.any { it == ';' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun payments(data: StoreData, payments: List<Payment>): ByteArray {
        val rows = mutableListOf("Data;Ricevuta;Cliente;Sede;Descrizione;Metodo;Importo")
        for (payment in payments.sortedBy { it.date }) {
            val member = data.member(payment.memberId)
            val client = member?.fullName ?: payment.note.ifEmpty { "Ospite" }
            val location = data.location(payment.locationId)?.name ?: ""
            rows.add(listOf(
                payment.date.shortDate(),
                payment.receiptNumber,
                client,
                location,
                payment.note.ifEmpty { payment.kindDescription },
                payment.method.title,
                String.format(Locale.ITALY, "%.2f", payment.amount)
            ).joinToString(";") { cell(it) })
        }
        val text = rows.joinToString("\r\n")
        return byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(StandardCharsets.UTF_8)
    }
}

object XlsxExporter {
    data class Sheet(val name: String, val rows: List<List<Any?>>)

    fun write(sheets: List<Sheet>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypes(sheets.size))
            put("_rels/.rels", rootRels())
            put("xl/workbook.xml", workbook(sheets))
            put("xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            put("xl/styles.xml", styles())
            sheets.forEachIndexed { index, sheet ->
                put("xl/worksheets/sheet${index + 1}.xml", worksheet(sheet.rows))
            }
        }
        return out.toByteArray()
    }

    private fun esc(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 32 || ch == '\t' || ch == '\n') append(ch)
            }
        }
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun contentTypes(count: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..count) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRels(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private fun workbook(sheets: List<Sheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { i, sheet ->
            append("""<sheet name="${esc(sheet.name.take(31))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRels(count: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${count + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun styles(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts><fills count="1"><fill><patternFill patternType="none"/></fill></fills><borders count="1"><border/></borders><cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellXfs></styleSheet>"""

    private fun worksheet(rows: List<List<Any?>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIndex, row ->
            append("""<row r="${rowIndex + 1}">""")
            row.forEachIndexed { colIndex, value ->
                if (value == null) return@forEachIndexed
                val ref = "${columnName(colIndex)}${rowIndex + 1}"
                when (value) {
                    is Number -> append("""<c r="$ref"><v>${value}</v></c>""")
                    is Boolean -> append("""<c r="$ref" t="b"><v>${if (value) 1 else 0}</v></c>""")
                    else -> append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${esc(value.toString())}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }
}

object ExcelExports {
    fun members(data: StoreData, at: Long = now()): ByteArray {
        val memberRows = mutableListOf<List<Any?>>(
            listOf("Nome", "Cognome", "Telefono", "Email", "Codice tessera", "Codice fiscale", "Attivo", "Sedi abilitate", "GDPR", "Marketing", "Note", "Abbonamento attivo", "Piano", "Crediti residui", "Inizio", "Scadenza", "Accessi totali", "Ultimo accesso", "Totale pagato")
        )
        for (member in data.members.sortedBy { it.lastName.lowercase() }) {
            val active = SubscriptionOps.bestMembership(data, member.id, null, at)
            val plan = data.plan(active?.planId)
            val memberCheckIns = data.checkIns.filter { it.memberId == member.id }
            val totalPaid = data.payments.filter { it.memberId == member.id }.sumOf { it.amount }
            memberRows.add(listOf(
                member.firstName, member.lastName, member.phone, member.email, member.cardCode, member.taxCode,
                if (member.isActive) "Sì" else "No",
                member.allowedLocationIDs.mapNotNull { data.location(it)?.name }.joinToString(", ").ifEmpty { "Tutte" },
                if (member.gdprConsent) "Sì" else "No", if (member.marketingConsent) "Sì" else "No", member.notes,
                if (active != null) "Sì" else "No", plan?.name ?: "", active?.creditsRemaining ?: "",
                active?.let { it.startDate.shortDate() } ?: "", active?.endDate?.let { it.shortDate() } ?: "",
                memberCheckIns.size, memberCheckIns.maxOfOrNull { it.date }?.shortDate() ?: "",
                String.format(Locale.ITALY, "%.2f", totalPaid)
            ))
        }
        val membershipRows = mutableListOf<List<Any?>>(
            listOf("Iscritto", "Piano", "Inizio", "Scadenza", "Crediti residui", "Prezzo pagato", "Stato", "Sede acquisto", "Note")
        )
        data.memberships.sortedByDescending { it.startDate }.forEach { m ->
            val plan = data.plan(m.planId)
            membershipRows.add(listOf(
                data.member(m.memberId)?.fullName ?: "", plan?.name ?: "", m.startDate.shortDate(),
                m.endDate?.shortDate() ?: "Nessuna", m.creditsRemaining, String.format(Locale.ITALY, "%.2f", m.pricePaid),
                m.status(plan, at).title, data.location(m.purchasedAtLocationId)?.name ?: "", m.notes
            ))
        }
        val checkInRows = mutableListOf<List<Any?>>(
            listOf("Data", "Ora", "Iscritto", "Tipo", "Sede", "Operatore", "Importo", "Note")
        )
        data.checkIns.sortedByDescending { it.date }.forEach { c ->
            checkInRows.add(listOf(
                c.date.shortDate(), c.date.shortTime(),
                data.member(c.memberId)?.fullName ?: c.note.ifEmpty { "Ospite" },
                c.kind.title, data.location(c.locationId)?.name ?: "", c.operatorName,
                String.format(Locale.ITALY, "%.2f", c.amountPaid), c.note
            ))
        }
        val paymentRows = mutableListOf<List<Any?>>(
            listOf("Data", "Ricevuta", "Cliente", "Sede", "Descrizione", "Metodo", "Importo")
        )
        data.payments.sortedByDescending { it.date }.forEach { p ->
            paymentRows.add(listOf(
                p.date.shortDate(), p.receiptNumber,
                data.member(p.memberId)?.fullName ?: p.note.ifEmpty { "Ospite" },
                data.location(p.locationId)?.name ?: "", p.note.ifEmpty { p.kindDescription },
                p.method.title, String.format(Locale.ITALY, "%.2f", p.amount)
            ))
        }
        return XlsxExporter.write(listOf(
            XlsxExporter.Sheet("Iscritti", memberRows),
            XlsxExporter.Sheet("Abbonamenti", membershipRows),
            XlsxExporter.Sheet("Accessi", checkInRows),
            XlsxExporter.Sheet("Pagamenti", paymentRows)
        ))
    }

    fun courses(data: StoreData, groupBy: String, at: Long = now()): ByteArray {
        data class Row(val group: String, val course: Course, val room: String, val instructor: String, val upcoming: Int, val booked: Int, val waitlist: Int)

        val rows = data.courses.map { course ->
            val sessions = data.sessions.filter { it.courseId == course.id && !it.isCancelled && it.startDate >= at.startOfDay() }
            val booked = sessions.sumOf { s -> s.confirmedBookings(data.bookings).size }
            val waitlist = sessions.sumOf { s -> s.waitlistBookings(data.bookings).size }
            val group = when (groupBy) {
                "discipline" -> course.name
                "instructor" -> data.instructor(course.instructorId)?.fullName ?: "Senza istruttore"
                else -> data.location(course.locationId)?.name ?: "Senza sede"
            }
            Row(group, course, data.room(course.roomId)?.name ?: "", data.instructor(course.instructorId)?.fullName ?: "", sessions.size, booked, waitlist)
        }.sortedWith(compareBy({ it.group.lowercase() }, { it.course.weekday }, { it.course.startHour }))

        val sheetRows = mutableListOf<List<Any?>>(
            listOf("Gruppo", "Corso", "Sede", "Sala", "Istruttore", "Giorno", "Orario", "Durata (min)", "Capienza", "Lezioni future", "Prenotati", "Lista attesa", "Posti disponibili")
        )
        rows.forEach { r ->
            val c = r.course
            sheetRows.add(listOf(
                r.group, c.name, data.location(c.locationId)?.name ?: "", r.room, r.instructor,
                weekdayName(c.weekday), String.format("%02d:%02d", c.startHour, c.startMinute),
                c.durationMinutes, c.capacity, r.upcoming, r.booked, r.waitlist, (c.capacity * r.upcoming - r.booked).coerceAtLeast(0)
            ))
        }
        val summaryRows = mutableListOf<List<Any?>>(listOf("Gruppo", "Corsi", "Lezioni future", "Prenotati", "Lista attesa"))
        rows.groupBy { it.group }.forEach { (group, items) ->
            summaryRows.add(listOf(group, items.size, items.sumOf { it.upcoming }, items.sumOf { it.booked }, items.sumOf { it.waitlist }))
        }
        return XlsxExporter.write(listOf(
            XlsxExporter.Sheet("Corsi", sheetRows),
            XlsxExporter.Sheet("Riepilogo", summaryRows)
        ))
    }
}

/** Generatore PDF minimale (A4, testo Helvetica) senza dipendenze esterne. */
object SimplePdf {
    fun create(title: String, lines: List<String>): ByteArray {
        val maxChars = 96
        val wrapped = mutableListOf<String>()
        lines.forEach { raw ->
            val clean = raw.replace("\t", "    ")
            if (clean.length <= maxChars) wrapped.add(clean)
            else {
                var rest = clean
                while (rest.length > maxChars) {
                    var cut = rest.lastIndexOf(' ', maxChars)
                    if (cut < 20) cut = maxChars
                    wrapped.add(rest.substring(0, cut))
                    rest = rest.substring(cut).trimStart()
                }
                if (rest.isNotEmpty()) wrapped.add(rest)
            }
        }
        val linesPerPage = 48
        val pages = if (wrapped.isEmpty()) listOf(emptyList()) else wrapped.chunked(linesPerPage)

        fun latin1(text: String): ByteArray = text.toByteArray(StandardCharsets.ISO_8859_1)
        fun escape(text: String): String = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        fun sanitize(text: String): String = buildString {
            text.forEach { ch -> append(if (ch.code in 32..255) ch else '?') }
        }

        val objects = mutableListOf<ByteArray>()
        // 1: Catalog, 2: Pages, 3: Font, poi pagine e contenuti.
        val pageCount = pages.size
        val pageIds = (0 until pageCount).map { 4 + it * 2 }
        val contentIds = pageIds.map { it + 1 }

        objects.add(latin1("<< /Type /Catalog /Pages 2 0 R >>"))
        objects.add(latin1("<< /Type /Pages /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] /Count $pageCount >>"))
        objects.add(latin1("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"))

        pages.forEachIndexed { pageIndex, pageLines ->
            val pageId = pageIds[pageIndex]
            val contentId = contentIds[pageIndex]
            objects.add(latin1("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents $contentId 0 R >>"))

            val content = StringBuilder()
            content.append("BT\n/F1 16 Tf\n50 790 Td\n")
            content.append("(${escape(sanitize(title))}) Tj\n")
            content.append("/F1 9 Tf\n0 -24 Td\n")
            var first = true
            for (line in pageLines) {
                if (!first) content.append("0 -15 Td\n")
                first = false
                content.append("(${escape(sanitize(line))}) Tj\n")
            }
            content.append("ET\n")
            val bytes = latin1(content.toString())
            objects.add(latin1("<< /Length ${bytes.size} >>\nstream\n") + bytes + latin1("endstream"))
        }

        val out = ByteArrayOutputStream()
        out.write(latin1("%PDF-1.4\n"))
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { index, body ->
            offsets.add(out.size())
            out.write(latin1("${index + 1} 0 obj\n"))
            out.write(body)
            out.write(latin1("\nendobj\n"))
        }
        val xrefOffset = out.size()
        out.write(latin1("xref\n0 ${objects.size + 1}\n"))
        out.write(latin1("0000000000 65535 f \n"))
        offsets.forEach { offset ->
            out.write(latin1(String.format(Locale.ROOT, "%010d 00000 n \n", offset)))
        }
        out.write(latin1("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n"))
        return out.toByteArray()
    }
}

object ReportExport {
    fun reportPdf(data: StoreData, from: Long, to: Long, locationId: String?, at: Long = now()): ByteArray {
        val locationName = data.location(locationId)?.name ?: "Tutte le sedi"
        val payments = Reporting.filtered(data.payments, from, to, locationId)
        val lines = mutableListOf<String>()
        lines.add("Attività: ${data.settings.businessName.ifBlank { "—" }}")
        lines.add("Periodo: ${from.shortDate()} - ${(to - 1).shortDate()}    Sede: $locationName")
        lines.add("Generato il: ${at.shortDate()} ${at.shortTime()}")
        lines.add("")
        lines.add("RIEPILOGO")
        lines.add("Incasso totale: ${Reporting.total(data.payments, from, to, locationId).euro()}")
        lines.add("Ingressi: ${Reporting.entryCount(data.checkIns, from, to, locationId)}")
        lines.add("Pagamenti: ${payments.size}    Ticket medio: ${Reporting.averageTicket(data.payments, from, to, locationId).euro()}")
        val newMembers = data.members.count { it.createdAt >= from && it.createdAt < to }
        lines.add("Nuovi iscritti: $newMembers")
        lines.add("")
        lines.add("INCASSI PER METODO")
        Reporting.methodTotals(data.payments, from, to, locationId).forEach {
            lines.add("- ${it.method.title}: ${it.amount.euro()} (${it.count})")
        }
        if (locationId == null) {
            lines.add("")
            lines.add("INCASSI PER SEDE")
            Reporting.locationTotals(data, from, to).forEach {
                lines.add("- ${it.name}: ${it.amount.euro()} (${it.count})")
            }
        }
        val occupancy = Reporting.occupancy(data, from, to)
        if (occupancy.isNotEmpty()) {
            lines.add("")
            lines.add("OCCUPAZIONE LEZIONI")
            occupancy.take(30).forEach {
                lines.add("- ${it.name}: ${it.booked}/${it.capacity} (${String.format(Locale.ITALY, "%.0f", it.rate * 100)}%)")
            }
        }
        lines.add("")
        lines.add("DETTAGLIO PAGAMENTI")
        payments.sortedBy { it.date }.take(120).forEach { p ->
            val client = data.member(p.memberId)?.fullName ?: p.note.ifEmpty { "Ospite" }
            lines.add("${p.date.shortDate()}  ${p.receiptNumber}  $client  ${p.method.title}  ${p.amount.euro()}")
        }
        return SimplePdf.create("Report incassi - Presenze Pro", lines)
    }
}

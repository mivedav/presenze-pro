package com.presenzepro.app.services

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lettura/scrittura minimale di file Excel (.xlsx) senza dipendenze esterne.
 * Scrive OOXML con stringhe inline e legge anche i file salvati da Excel/LibreOffice
 * (stringhe condivise, celle inline, numeri e date seriali). Tutto offline.
 */
class XlsxException(message: String) : Exception(message)

sealed interface XlsxCell {
    data class Text(val value: String) : XlsxCell
    data class Number(val value: Double, val integer: Boolean = false) : XlsxCell
    data object Empty : XlsxCell

    companion object {
        fun text(value: String?): XlsxCell = if (value.isNullOrEmpty()) Empty else Text(value)
        fun int(value: Int): XlsxCell = Number(value.toDouble(), integer = true)
        fun double(value: Double): XlsxCell = Number(value, integer = false)
        fun flag(value: Boolean): XlsxCell = Text(if (value) "Sì" else "No")
    }
}

data class XlsxSheet(val name: String, val rows: List<List<XlsxCell>>)

object XlsxWriter {

    fun write(sheets: List<XlsxSheet>): ByteArray {
        require(sheets.isNotEmpty()) { "Il file Excel deve contenere almeno un foglio." }
        val files = LinkedHashMap<String, ByteArray>()
        files["[Content_Types].xml"] = contentTypes(sheets.size).toByteArray(Charsets.UTF_8)
        files["_rels/.rels"] = rootRels.toByteArray(Charsets.UTF_8)
        files["xl/workbook.xml"] = workbookXml(sheets).toByteArray(Charsets.UTF_8)
        files["xl/_rels/workbook.xml.rels"] = workbookRels(sheets.size).toByteArray(Charsets.UTF_8)
        files["xl/styles.xml"] = stylesXml.toByteArray(Charsets.UTF_8)
        sheets.forEachIndexed { index, sheet ->
            files["xl/worksheets/sheet${index + 1}.xml"] = worksheetXml(sheet).toByteArray(Charsets.UTF_8)
        }

        val out = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun contentTypes(sheetCount: Int): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
        append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
        for (i in 1..sheetCount) {
            append("<Override PartName=\"/xl/worksheets/sheet$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
        }
        append("</Types>")
    }

    private val rootRels =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    private fun workbookXml(sheets: List<XlsxSheet>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
        append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
        append("<sheets>")
        sheets.forEachIndexed { index, sheet ->
            append("<sheet name=\"${escapeXml(sheetName(sheet.name, index))}\" sheetId=\"${index + 1}\" r:id=\"rId${index + 1}\"/>")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRels(sheetCount: Int): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        for (i in 1..sheetCount) {
            append("<Relationship Id=\"rId$i\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$i.xml\"/>")
        }
        append("</Relationships>")
    }

    private val stylesXml =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs>" +
            "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
            "</styleSheet>"

    private fun worksheetXml(sheet: XlsxSheet): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<sheetData>")
        sheet.rows.forEachIndexed { rowIndex, row ->
            val rowNumber = rowIndex + 1
            append("<row r=\"$rowNumber\">")
            row.forEachIndexed { colIndex, cell ->
                if (cell is XlsxCell.Empty) return@forEachIndexed
                val ref = "${columnName(colIndex)}$rowNumber"
                when (cell) {
                    is XlsxCell.Text -> {
                        append("<c r=\"$ref\" t=\"inlineStr\" s=\"${if (rowIndex == 0) 1 else 0}\"><is><t xml:space=\"preserve\">")
                        append(escapeXml(cell.value))
                        append("</t></is></c>")
                    }
                    is XlsxCell.Number -> {
                        val value = if (cell.integer) cell.value.toLong().toString()
                        else BigDecimal.valueOf(cell.value).stripTrailingZeros().toPlainString()
                        append("<c r=\"$ref\" s=\"${if (rowIndex == 0) 1 else 0}\"><v>$value</v></c>")
                    }
                    XlsxCell.Empty -> Unit
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun sheetName(name: String, index: Int): String {
        val cleaned = name.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(31)
        return cleaned.ifEmpty { "Foglio${index + 1}" }
    }

    private fun escapeXml(value: String): String = buildString(value.length + 16) {
        for (ch in value) {
            when {
                ch == '&' -> append("&amp;")
                ch == '<' -> append("&lt;")
                ch == '>' -> append("&gt;")
                ch == '"' -> append("&quot;")
                ch == '\'' -> append("&apos;")
                ch == '\t' || ch == '\n' || ch == '\r' -> append(ch)
                ch.code < 0x20 -> Unit
                else -> append(ch)
            }
        }
    }
}

object XlsxReader {

    data class ReadSheet(val name: String, val rows: List<List<String>>)

    private const val MAX_ENTRY_BYTES = 20 * 1024 * 1024

    fun read(bytes: ByteArray): List<ReadSheet> {
        if (bytes.isEmpty()) throw XlsxException("Il file Excel è vuoto.")
        val files = unzip(bytes)
        val sharedStrings = files["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val workbook = files["xl/workbook.xml"]
            ?: throw XlsxException("File Excel non valido: manca il foglio di lavoro.")
        val rels = files["xl/_rels/workbook.xml.rels"]?.let { parseRelationships(it) } ?: emptyMap()
        val sheetRefs = parseWorkbookSheets(workbook)
        if (sheetRefs.isEmpty()) throw XlsxException("Il file Excel non contiene fogli di lavoro.")

        val result = mutableListOf<ReadSheet>()
        for ((name, relId) in sheetRefs) {
            val target = rels[relId] ?: continue
            val path = resolvePath("xl", target)
            val xml = files[path] ?: continue
            result.add(ReadSheet(name, parseWorksheet(xml, sharedStrings)))
        }
        if (result.isEmpty()) throw XlsxException("Nessun foglio leggibile nel file Excel.")
        return result
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val files = LinkedHashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        total += read
                        if (out.size() > MAX_ENTRY_BYTES || total > MAX_ENTRY_BYTES * 2) {
                            throw XlsxException("Il file Excel è troppo grande.")
                        }
                    }
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    files[name] = out.toByteArray()
                }
            }
        } catch (e: XlsxException) {
            throw e
        } catch (e: Exception) {
            throw XlsxException("Il file selezionato non è un file Excel valido.")
        }
        if (files.isEmpty()) throw XlsxException("Il file selezionato non è un file Excel valido.")
        return files
    }

    private fun resolvePath(base: String, target: String): String {
        val raw = if (target.startsWith("/")) target.trimStart('/') else "$base/$target"
        val parts = mutableListOf<String>()
        for (segment in raw.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/")
    }

    private fun parseXml(bytes: ByteArray): Element {
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = false
            try { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
            try { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) } catch (_: Exception) {}
            try { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) } catch (_: Exception) {}
            val builder = factory.newDocumentBuilder()
            return builder.parse(ByteArrayInputStream(bytes)).documentElement
        } catch (e: Exception) {
            throw XlsxException("Contenuto Excel non valido.")
        }
    }

    private fun localName(node: Node): String {
        val name = node.localName ?: node.nodeName
        return name.substringAfter(':')
    }

    private fun childElements(element: Element, name: String? = null): List<Element> {
        val result = mutableListOf<Element>()
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            if (name == null || localName(el) == name) result.add(el)
        }
        return result
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val root = parseXml(xmlBytes)
        return childElements(root, "si").map { si ->
            val parts = mutableListOf<String>()
            fun collectText(element: Element) {
                for (child in childElements(element)) {
                    if (localName(child) == "t") {
                        parts.add(child.textContent ?: "")
                    } else {
                        collectText(child)
                    }
                }
            }
            collectText(si)
            parts.joinToString("")
        }
    }

    private fun parseRelationships(xmlBytes: ByteArray): Map<String, String> {
        val root = parseXml(xmlBytes)
        val map = mutableMapOf<String, String>()
        for (rel in childElements(root, "Relationship")) {
            val id = rel.getAttribute("Id")
            val target = rel.getAttribute("Target")
            if (id.isNotEmpty() && target.isNotEmpty()) map[id] = target
        }
        return map
    }

    private fun parseWorkbookSheets(xmlBytes: ByteArray): List<Pair<String, String>> {
        val root = parseXml(xmlBytes)
        val sheets = mutableListOf<Pair<String, String>>()
        val sheetsElement = childElements(root, "sheets").firstOrNull() ?: root
        for (sheet in childElements(sheetsElement, "sheet")) {
            val name = sheet.getAttribute("name").ifEmpty { "Foglio ${sheets.size + 1}" }
            var relId = ""
            val attrs = sheet.attributes
            for (i in 0 until attrs.length) {
                val attr = attrs.item(i)
                if (attr.nodeName == "r:id" || attr.localName == "id") relId = attr.nodeValue ?: ""
            }
            if (relId.isNotEmpty()) sheets.add(name to relId)
        }
        return sheets
    }

    private fun parseWorksheet(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val root = parseXml(xmlBytes)
        val rows = mutableListOf<List<String>>()
        val sheetData = childElements(root, "sheetData").firstOrNull() ?: return rows
        for (rowEl in childElements(sheetData, "row")) {
            val cells = mutableListOf<String>()
            var nextColumn = 0
            for (cellEl in childElements(rowEl, "c")) {
                val ref = cellEl.getAttribute("r")
                val column = if (ref.isNotEmpty()) columnIndex(ref) else nextColumn
                while (cells.size < column) cells.add("")
                val type = cellEl.getAttribute("t")
                val value = when (type) {
                    "s" -> {
                        val index = childElements(cellEl, "v").firstOrNull()?.textContent?.trim()?.toIntOrNull()
                        index?.let { sharedStrings.getOrNull(it) } ?: ""
                    }
                    "inlineStr" -> childElements(cellEl, "is").firstOrNull()?.textContent ?: ""
                    "b" -> if (childElements(cellEl, "v").firstOrNull()?.textContent?.trim() == "1") "1" else "0"
                    "e" -> ""
                    else -> childElements(cellEl, "v").firstOrNull()?.textContent ?: ""
                }
                if (column < cells.size) cells[column] = value else cells.add(value)
                nextColumn = column + 1
            }
            rows.add(cells)
        }
        return rows
    }

    private fun columnIndex(ref: String): Int {
        var result = 0
        var found = false
        for (ch in ref) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                found = true
                result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (found) result - 1 else 0
    }
}

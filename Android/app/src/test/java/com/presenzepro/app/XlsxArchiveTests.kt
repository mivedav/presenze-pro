package com.presenzepro.app

import com.presenzepro.app.services.XlsxCell
import com.presenzepro.app.services.XlsxException
import com.presenzepro.app.services.XlsxReader
import com.presenzepro.app.services.XlsxSheet
import com.presenzepro.app.services.XlsxWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class XlsxArchiveTests {

    @Test
    fun testWriteAndReadRoundTrip() {
        val bytes = XlsxWriter.write(
            listOf(
                XlsxSheet(
                    "Iscritti",
                    listOf(
                        listOf(XlsxCell.Text("Nome"), XlsxCell.Text("Importo"), XlsxCell.Text("Note")),
                        listOf(XlsxCell.Text("Città & <test> \"quote\""), XlsxCell.double(12.5), XlsxCell.Empty),
                        listOf(XlsxCell.Text("Mario"), XlsxCell.int(3), XlsxCell.Text("Riga con\nnuova linea"))
                    )
                ),
                XlsxSheet(
                    "Riepilogo",
                    listOf(
                        listOf(XlsxCell.Text("Sede"), XlsxCell.int(2)),
                        listOf(XlsxCell.Text("Sede Centro"), XlsxCell.int(4))
                    )
                )
            )
        )
        val sheets = XlsxReader.read(bytes)
        assertEquals(2, sheets.size)
        assertEquals("Iscritti", sheets[0].name)
        assertEquals("Riepilogo", sheets[1].name)
        val rows = sheets[0].rows
        assertEquals(3, rows.size)
        assertEquals(listOf("Nome", "Importo", "Note"), rows[0])
        assertEquals("Città & <test> \"quote\"", rows[1][0])
        assertEquals("12.5", rows[1][1])
        assertEquals(2, rows[1].size)
        assertEquals("3", rows[2][1])
        assertEquals("Riga con\nnuova linea", rows[2][2])
        assertEquals(listOf("Sede Centro", "4"), sheets[1].rows[1])
    }

    @Test
    fun testEmptyWorkbookHasHeaderOnly() {
        val bytes = XlsxWriter.write(listOf(XlsxSheet("Corsi", listOf(listOf(XlsxCell.Text("Sede"))))))
        val sheets = XlsxReader.read(bytes)
        assertEquals(1, sheets.size)
        assertEquals(listOf(listOf("Sede")), sheets[0].rows)
    }

    @Test
    fun testReadSharedStringsAndExcelTypes() {
        val bytes = zipOf(
            "[Content_Types].xml" to "<?xml version=\"1.0\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>",
            "_rels/.rels" to "<?xml version=\"1.0\"?><Relationships/>",
            "xl/workbook.xml" to "<?xml version=\"1.0\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Dati\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
            "xl/_rels/workbook.xml.rels" to "<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"/xl/worksheets/sheet1.xml\"/></Relationships>",
            "xl/sharedStrings.xml" to "<?xml version=\"1.0\"?><sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><si><t>Nome</t></si><si><r><t>Ri</t></r><r><t>ch</t></r></si></sst>",
            "xl/worksheets/sheet1.xml" to "<?xml version=\"1.0\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData><row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"s\"><v>1</v></c></row><row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>Mario</t></is></c><c r=\"B2\"><v>45123</v></c><c r=\"C2\" t=\"str\"><v>ok</v></c></row></sheetData></worksheet>"
        )
        val sheets = XlsxReader.read(bytes)
        assertEquals(1, sheets.size)
        assertEquals("Dati", sheets[0].name)
        assertEquals(listOf("Nome", "Rich"), sheets[0].rows[0])
        assertEquals(listOf("Mario", "45123", "ok"), sheets[0].rows[1])
    }

    @Test
    fun testInvalidFileRaisesItalianError() {
        try {
            XlsxReader.read("non è un excel".toByteArray())
            fail("Attesa XlsxException")
        } catch (e: XlsxException) {
            assertTrue(e.message!!.contains("Excel"))
        }
        try {
            XlsxReader.read(ByteArray(0))
            fail("Attesa XlsxException")
        } catch (e: XlsxException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}

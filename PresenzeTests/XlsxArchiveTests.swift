import Foundation
import XCTest
@testable import Presenze

final class XlsxArchiveTests: XCTestCase {

    func testWriteAndReadRoundTrip() throws {
        let bytes = try XlsxWriter.write(sheets: [
            XlsxSheet(
                name: "Iscritti",
                rows: [
                    [.text("Nome"), .text("Importo"), .text("Note")],
                    [.text("Città & <test> \"quote\""), .double(12.5), .empty],
                    [.text("Mario"), .int(3), .text("Riga con\nnuova linea")]
                ]
            ),
            XlsxSheet(
                name: "Riepilogo",
                rows: [
                    [.text("Sede"), .int(2)],
                    [.text("Sede Centro"), .int(4)]
                ]
            )
        ])
        let sheets = try XlsxReader.read(bytes)
        XCTAssertEqual(sheets.count, 2)
        XCTAssertEqual(sheets[0].name, "Iscritti")
        XCTAssertEqual(sheets[1].name, "Riepilogo")
        let rows = sheets[0].rows
        XCTAssertEqual(rows.count, 3)
        XCTAssertEqual(rows[0], ["Nome", "Importo", "Note"])
        XCTAssertEqual(rows[1][0], "Città & <test> \"quote\"")
        XCTAssertEqual(rows[1][1], "12.5")
        XCTAssertEqual(rows[1].count, 3)
        XCTAssertEqual(rows[1][2], "")
        XCTAssertEqual(rows[2][1], "3")
        XCTAssertEqual(rows[2][2], "Riga con\nnuova linea")
        XCTAssertEqual(sheets[1].rows[1], ["Sede Centro", "4"])
    }

    func testEmptyWorkbookHasHeaderOnly() throws {
        let bytes = try XlsxWriter.write(sheets: [
            XlsxSheet(name: "Corsi", rows: [[.text("Sede")]])
        ])
        let sheets = try XlsxReader.read(bytes)
        XCTAssertEqual(sheets.count, 1)
        XCTAssertEqual(sheets[0].rows, [["Sede"]])
    }

    func testReadSharedStringsAndExcelTypes() throws {
        let files: [(String, Data)] = [
            ("[Content_Types].xml", Data("<?xml version=\"1.0\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>".utf8)),
            ("_rels/.rels", Data("<?xml version=\"1.0\"?><Relationships/>".utf8)),
            ("xl/workbook.xml", Data("<?xml version=\"1.0\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Dati\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>".utf8)),
            ("xl/_rels/workbook.xml.rels", Data("<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"/xl/worksheets/sheet1.xml\"/></Relationships>".utf8)),
            ("xl/sharedStrings.xml", Data("<?xml version=\"1.0\"?><sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><si><t>Nome</t></si><si><r><t>Ri</t></r><r><t>ch</t></r></si></sst>".utf8)),
            ("xl/worksheets/sheet1.xml", Data("<?xml version=\"1.0\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData><row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"s\"><v>1</v></c></row><row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>Mario</t></is></c><c r=\"B2\"><v>45123</v></c><c r=\"C2\" t=\"str\"><v>ok</v></c></row></sheetData></worksheet>".utf8))
        ]
        let bytes = try ZipArchive.build(files: files)
        let sheets = try XlsxReader.read(bytes)
        XCTAssertEqual(sheets.count, 1)
        XCTAssertEqual(sheets[0].name, "Dati")
        XCTAssertEqual(sheets[0].rows[0], ["Nome", "Rich"])
        XCTAssertEqual(sheets[0].rows[1], ["Mario", "45123", "ok"])
    }

    func testInvalidFileRaisesItalianError() {
        XCTAssertThrowsError(try XlsxReader.read(Data("non è un excel".utf8))) { error in
            XCTAssertTrue(error.localizedDescription.contains("Excel"))
        }
        XCTAssertThrowsError(try XlsxReader.read(Data())) { error in
            XCTAssertFalse(error.localizedDescription.isEmpty)
        }
    }
}

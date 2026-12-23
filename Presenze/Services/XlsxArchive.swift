import Foundation
import Compression

enum XlsxError: LocalizedError {
    case invalid(String)

    var errorDescription: String? {
        switch self {
        case .invalid(let message): return message
        }
    }
}

enum XlsxCell {
    case text(String)
    case int(Int)
    case double(Double)
    case empty
}

struct XlsxSheet {
    let name: String
    let rows: [[XlsxCell]]

    init(name: String, rows: [[XlsxCell]]) {
        self.name = name
        self.rows = rows
    }
}

struct XlsxReadSheet {
    let name: String
    let rows: [[String]]
}

enum XlsxWriter {
    static func write(sheets: [XlsxSheet]) throws -> Data {
        guard !sheets.isEmpty else {
            throw XlsxError.invalid("Il file Excel deve contenere almeno un foglio.")
        }
        var files: [(String, Data)] = []
        files.append(("[Content_Types].xml", Data(contentTypes(sheetCount: sheets.count).utf8)))
        files.append(("_rels/.rels", Data(rootRels.utf8)))
        files.append(("xl/workbook.xml", Data(workbookXml(sheets: sheets).utf8)))
        files.append(("xl/_rels/workbook.xml.rels", Data(workbookRels(sheetCount: sheets.count).utf8)))
        files.append(("xl/styles.xml", Data(stylesXml.utf8)))
        for (index, sheet) in sheets.enumerated() {
            files.append(("xl/worksheets/sheet\(index + 1).xml", Data(worksheetXml(sheet: sheet).utf8)))
        }
        return try ZipArchive.build(files: files)
    }

    private static func contentTypes(sheetCount: Int) -> String {
        var xml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        xml += "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
        xml += "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
        xml += "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
        xml += "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
        xml += "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
        for index in 1...max(sheetCount, 1) {
            xml += "<Override PartName=\"/xl/worksheets/sheet\(index).xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
        }
        xml += "</Types>"
        return xml
    }

    private static let rootRels =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private static func workbookXml(sheets: [XlsxSheet]) -> String {
        var xml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        xml += "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
        xml += "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
        xml += "<sheets>"
        for (index, sheet) in sheets.enumerated() {
            xml += "<sheet name=\"\(escapeXml(sheetName(sheet.name, index: index)))\" sheetId=\"\(index + 1)\" r:id=\"rId\(index + 1)\"/>"
        }
        xml += "</sheets></workbook>"
        return xml
    }

    private static func workbookRels(sheetCount: Int) -> String {
        var xml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        xml += "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
        for index in 1...max(sheetCount, 1) {
            xml += "<Relationship Id=\"rId\(index)\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet\(index).xml\"/>"
        }
        xml += "</Relationships>"
        return xml
    }

    private static let stylesXml =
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

    private static func worksheetXml(sheet: XlsxSheet) -> String {
        var xml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        xml += "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
        xml += "<sheetData>"
        for (rowIndex, row) in sheet.rows.enumerated() {
            let rowNumber = rowIndex + 1
            let style = rowIndex == 0 ? 1 : 0
            xml += "<row r=\"\(rowNumber)\">"
            for (colIndex, cell) in row.enumerated() {
                let ref = "\(columnName(colIndex))\(rowNumber)"
                switch cell {
                case .empty:
                    continue
                case .text(let value):
                    xml += "<c r=\"\(ref)\" t=\"inlineStr\" s=\"\(style)\"><is><t xml:space=\"preserve\">\(escapeXml(value))</t></is></c>"
                case .int(let value):
                    xml += "<c r=\"\(ref)\" s=\"\(style)\"><v>\(value)</v></c>"
                case .double(let value):
                    xml += "<c r=\"\(ref)\" s=\"\(style)\"><v>\(numberText(value))</v></c>"
                }
            }
            xml += "</row>"
        }
        xml += "</sheetData></worksheet>"
        return xml
    }

    private static func numberText(_ value: Double) -> String {
        guard value.isFinite else { return "0" }
        if value == value.rounded() && abs(value) < 1_000_000_000_000_000 {
            return String(Int64(value))
        }
        return String(value)
    }

    private static func columnName(_ index: Int) -> String {
        var n = index
        var chars: [Character] = []
        while n >= 0 {
            let remainder = n % 26
            let scalar = UnicodeScalar(UInt8(65 + remainder))
            chars.append(Character(scalar))
            n = n / 26 - 1
        }
        return String(chars.reversed())
    }

    private static func sheetName(_ name: String, index: Int) -> String {
        let invalid = CharacterSet(charactersIn: "\\/?*[]:")
        let cleaned = name.components(separatedBy: invalid).joined(separator: " ").trimmed
        let limited = String(cleaned.prefix(31))
        return limited.isEmpty ? "Foglio\(index + 1)" : limited
    }

    private static func escapeXml(_ value: String) -> String {
        var out = ""
        for scalar in value.unicodeScalars {
            switch scalar.value {
            case 38: out += "&amp;"
            case 60: out += "&lt;"
            case 62: out += "&gt;"
            case 34: out += "&quot;"
            case 39: out += "&apos;"
            case 0x09, 0x0A, 0x0D: out.unicodeScalars.append(scalar)
            case 0..<0x20: continue
            default: out.unicodeScalars.append(scalar)
            }
        }
        return out
    }
}

enum XlsxReader {
    private static let maxEntryBytes = 20 * 1024 * 1024
    private static let maxTotalBytes = 40 * 1024 * 1024

    static func read(_ data: Data) throws -> [XlsxReadSheet] {
        guard !data.isEmpty else {
            throw XlsxError.invalid("Il file Excel è vuoto.")
        }
        let files = try ZipArchive.extract(data: data, maxEntryBytes: maxEntryBytes, maxTotalBytes: maxTotalBytes)
        guard let workbookData = entry(named: "xl/workbook.xml", in: files) else {
            throw XlsxError.invalid("File Excel non valido: manca il foglio di lavoro.")
        }
        let sharedStrings: [String]
        if let sharedData = entry(named: "xl/sharedStrings.xml", in: files) {
            sharedStrings = try parseSharedStrings(sharedData)
        } else {
            sharedStrings = []
        }
        let rels: [String: String]
        if let relsData = entry(named: "xl/_rels/workbook.xml.rels", in: files) {
            rels = try parseRelationships(relsData)
        } else {
            rels = [:]
        }
        let sheetRefs = try parseWorkbookSheets(workbookData)
        guard !sheetRefs.isEmpty else {
            throw XlsxError.invalid("Il file Excel non contiene fogli di lavoro.")
        }

        var result: [XlsxReadSheet] = []
        for (index, ref) in sheetRefs.enumerated() {
            let target = rels[ref.relId] ?? "worksheets/sheet\(index + 1).xml"
            let path = resolvePath(base: "xl", target: target)
            guard let sheetData = entry(named: path, in: files) else { continue }
            let rows = try parseWorksheet(sheetData, sharedStrings: sharedStrings)
            result.append(XlsxReadSheet(name: ref.name, rows: rows))
        }
        guard !result.isEmpty else {
            throw XlsxError.invalid("Nessun foglio leggibile nel file Excel.")
        }
        return result
    }

    private static func entry(named name: String, in files: [String: Data]) -> Data? {
        if let exact = files[name] { return exact }
        let lower = name.lowercased()
        return files.first(where: { $0.key.lowercased() == lower })?.value
    }

    private static func resolvePath(base: String, target: String) -> String {
        let raw: String
        if target.hasPrefix("/") {
            raw = String(target.dropFirst())
        } else {
            raw = base + "/" + target
        }
        var parts: [String] = []
        for segment in raw.split(separator: "/", omittingEmptySubsequences: false) {
            switch segment {
            case "", ".":
                continue
            case "..":
                if !parts.isEmpty { parts.removeLast() }
            default:
                parts.append(String(segment))
            }
        }
        return parts.joined(separator: "/")
    }

    private static func parseSharedStrings(_ data: Data) throws -> [String] {
        let delegate = SharedStringsDelegate()
        let parser = XMLParser(data: data)
        parser.delegate = delegate
        guard parser.parse() else {
            throw XlsxError.invalid("Contenuto Excel non valido.")
        }
        return delegate.strings
    }

    private static func parseRelationships(_ data: Data) throws -> [String: String] {
        let delegate = RelationshipsDelegate()
        let parser = XMLParser(data: data)
        parser.delegate = delegate
        guard parser.parse() else {
            throw XlsxError.invalid("Contenuto Excel non valido.")
        }
        return delegate.relationships
    }

    private static func parseWorkbookSheets(_ data: Data) throws -> [(name: String, relId: String)] {
        let delegate = WorkbookSheetsDelegate()
        let parser = XMLParser(data: data)
        parser.delegate = delegate
        guard parser.parse() else {
            throw XlsxError.invalid("Contenuto Excel non valido.")
        }
        return delegate.sheets
    }

    private static func parseWorksheet(_ data: Data, sharedStrings: [String]) throws -> [[String]] {
        let delegate = WorksheetDelegate(sharedStrings: sharedStrings)
        let parser = XMLParser(data: data)
        parser.delegate = delegate
        guard parser.parse() else {
            throw XlsxError.invalid("Contenuto Excel non valido.")
        }
        return delegate.paddedRows()
    }
}

// MARK: - XML delegates

private func localElementName(_ name: String) -> String {
    name.split(separator: ":").last.map(String.init) ?? name
}

private final class SharedStringsDelegate: NSObject, XMLParserDelegate {
    var strings: [String] = []
    private var current = ""
    private var inSI = false
    private var collectingText = false
    private var phoneticDepth = 0

    func parser(
        _ parser: XMLParser,
        didStartElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?,
        attributes attributeDict: [String: String] = [:]
    ) {
        let name = localElementName(elementName)
        if name == "si" {
            inSI = true
            current = ""
        } else if inSI && name == "rPh" {
            phoneticDepth += 1
        } else if inSI && name == "t" && phoneticDepth == 0 {
            collectingText = true
        }
    }

    func parser(_ parser: XMLParser, foundCharacters string: String) {
        if inSI && collectingText && phoneticDepth == 0 {
            current += string
        }
    }

    func parser(
        _ parser: XMLParser,
        didEndElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?
    ) {
        let name = localElementName(elementName)
        if name == "t" {
            collectingText = false
        } else if name == "rPh" && phoneticDepth > 0 {
            phoneticDepth -= 1
        } else if name == "si" {
            strings.append(current)
            current = ""
            inSI = false
            collectingText = false
        }
    }
}

private final class RelationshipsDelegate: NSObject, XMLParserDelegate {
    var relationships: [String: String] = [:]

    func parser(
        _ parser: XMLParser,
        didStartElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?,
        attributes attributeDict: [String: String] = [:]
    ) {
        guard localElementName(elementName) == "Relationship" else { return }
        if let id = attributeDict["Id"], let target = attributeDict["Target"], !id.isEmpty, !target.isEmpty {
            relationships[id] = target
        }
    }
}

private final class WorkbookSheetsDelegate: NSObject, XMLParserDelegate {
    var sheets: [(name: String, relId: String)] = []

    func parser(
        _ parser: XMLParser,
        didStartElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?,
        attributes attributeDict: [String: String] = [:]
    ) {
        guard localElementName(elementName) == "sheet" else { return }
        let name = attributeDict["name"].flatMap { $0.isEmpty ? nil : $0 } ?? "Foglio \(sheets.count + 1)"
        var relId = ""
        for (key, value) in attributeDict {
            if key == "r:id" || key.hasSuffix(":id") || key == "id" {
                relId = value
                break
            }
        }
        if !relId.isEmpty {
            sheets.append((name: name, relId: relId))
        }
    }
}

private final class WorksheetDelegate: NSObject, XMLParserDelegate {
    private let sharedStrings: [String]
    private var rows: [[String]] = []
    private var currentRow: [String] = []
    private var nextColumn = 0
    private var currentRowNumber: Int?
    private var inCell = false
    private var cellType = ""
    private var cellColumn = 0
    private var cellValue = ""
    private var readingValue = false
    private var readingInlineText = false
    private var inCellText = false
    private var phoneticDepth = 0

    init(sharedStrings: [String]) {
        self.sharedStrings = sharedStrings
    }

    func paddedRows() -> [[String]] {
        let maxColumns = rows.map(\.count).max() ?? 0
        return rows.map { row in
            if row.count >= maxColumns { return row }
            return row + Array(repeating: "", count: maxColumns - row.count)
        }
    }

    func parser(
        _ parser: XMLParser,
        didStartElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?,
        attributes attributeDict: [String: String] = [:]
    ) {
        let name = localElementName(elementName)
        switch name {
        case "row":
            currentRow = []
            nextColumn = 0
            currentRowNumber = attributeDict["r"].flatMap { Int($0) }
        case "c":
            inCell = true
            cellType = attributeDict["t"] ?? ""
            let ref = attributeDict["r"] ?? ""
            cellColumn = ref.isEmpty ? nextColumn : columnIndex(from: ref)
            cellValue = ""
            readingValue = false
            readingInlineText = false
            inCellText = false
            phoneticDepth = 0
        case "v":
            if inCell {
                readingValue = true
            }
        case "is":
            if inCell {
                readingInlineText = true
            }
        case "rPh":
            if inCell {
                phoneticDepth += 1
            }
        case "t":
            if inCell && readingInlineText && phoneticDepth == 0 {
                inCellText = true
            }
        default:
            break
        }
    }

    func parser(_ parser: XMLParser, foundCharacters string: String) {
        if inCell && (readingValue || (inCellText && phoneticDepth == 0)) {
            cellValue += string
        }
    }

    func parser(
        _ parser: XMLParser,
        didEndElement elementName: String,
        namespaceURI: String?,
        qualifiedName qName: String?
    ) {
        let name = localElementName(elementName)
        switch name {
        case "v":
            readingValue = false
        case "t":
            inCellText = false
        case "is":
            readingInlineText = false
        case "rPh":
            if phoneticDepth > 0 { phoneticDepth -= 1 }
        case "c":
            guard inCell else { return }
            let value: String
            switch cellType {
            case "s":
                if let index = Int(cellValue.trimmingCharacters(in: .whitespacesAndNewlines)),
                   index >= 0, index < sharedStrings.count {
                    value = sharedStrings[index]
                } else {
                    value = ""
                }
            case "inlineStr":
                value = cellValue
            case "b":
                value = cellValue.trimmingCharacters(in: .whitespacesAndNewlines) == "1" ? "1" : "0"
            case "e":
                value = ""
            default:
                value = cellValue
            }
            while currentRow.count < cellColumn {
                currentRow.append("")
            }
            if cellColumn < currentRow.count {
                currentRow[cellColumn] = value
            } else {
                currentRow.append(value)
            }
            nextColumn = cellColumn + 1
            inCell = false
            readingValue = false
            readingInlineText = false
            inCellText = false
        case "row":
            if let number = currentRowNumber, number > rows.count + 1 {
                while rows.count < number - 1 {
                    rows.append([])
                }
            }
            rows.append(currentRow)
            currentRow = []
            currentRowNumber = nil
        default:
            break
        }
    }

    private func columnIndex(from ref: String) -> Int {
        var result = 0
        var found = false
        for scalar in ref.unicodeScalars {
            let value = scalar.value
            if value >= 65 && value <= 90 {
                found = true
                result = result * 26 + Int(value - 65 + 1)
            } else if value >= 97 && value <= 122 {
                found = true
                result = result * 26 + Int(value - 97 + 1)
            } else {
                break
            }
        }
        return found ? result - 1 : 0
    }
}

// MARK: - ZIP archive

enum ZipArchive {
    private static let crcTable: [UInt32] = (0..<256).map { index in
        var value = UInt32(index)
        for _ in 0..<8 {
            value = (value & 1) != 0 ? (0xEDB88320 ^ (value >> 1)) : (value >> 1)
        }
        return value
    }

    static func crc32(_ data: Data) -> UInt32 {
        var crc: UInt32 = 0xFFFFFFFF
        for byte in data {
            let index = Int((crc ^ UInt32(byte)) & 0xFF)
            crc = crcTable[index] ^ (crc >> 8)
        }
        return crc ^ 0xFFFFFFFF
    }

    static func build(files: [(String, Data)]) throws -> Data {
        var archive = Data()
        var central = Data()
        for (name, contents) in files {
            let nameData = Data(name.utf8)
            let crc = crc32(contents)
            let size = UInt32(contents.count)
            let offset = UInt32(archive.count)

            archive.appendUInt32(0x04034b50)
            archive.appendUInt16(20)
            archive.appendUInt16(0x0800)
            archive.appendUInt16(0) // stored
            archive.appendUInt16(0)
            archive.appendUInt16(0)
            archive.appendUInt32(crc)
            archive.appendUInt32(size)
            archive.appendUInt32(size)
            archive.appendUInt16(UInt16(nameData.count))
            archive.appendUInt16(0)
            archive.append(nameData)
            archive.append(contents)

            central.appendUInt32(0x02014b50)
            central.appendUInt16(20)
            central.appendUInt16(20)
            central.appendUInt16(0x0800)
            central.appendUInt16(0) // stored
            central.appendUInt16(0)
            central.appendUInt16(0)
            central.appendUInt32(crc)
            central.appendUInt32(size)
            central.appendUInt32(size)
            central.appendUInt16(UInt16(nameData.count))
            central.appendUInt16(0)
            central.appendUInt16(0)
            central.appendUInt16(0)
            central.appendUInt16(0)
            central.appendUInt32(0)
            central.appendUInt32(offset)
            central.append(nameData)
        }
        let centralOffset = UInt32(archive.count)
        let centralSize = UInt32(central.count)
        archive.append(central)
        archive.appendUInt32(0x06054b50)
        archive.appendUInt16(0)
        archive.appendUInt16(0)
        archive.appendUInt16(UInt16(files.count))
        archive.appendUInt16(UInt16(files.count))
        archive.appendUInt32(centralSize)
        archive.appendUInt32(centralOffset)
        archive.appendUInt16(0)
        return archive
    }

    static func extract(data: Data, maxEntryBytes: Int, maxTotalBytes: Int) throws -> [String: Data] {
        let bytes = [UInt8](data)
        guard bytes.count >= 22 else {
            throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
        }
        let searchLimit = max(0, bytes.count - 22 - 65535)
        var eocd = -1
        var cursor = bytes.count - 22
        while cursor >= searchLimit {
            if bytes[cursor] == 0x50 && bytes[cursor + 1] == 0x4B && bytes[cursor + 2] == 0x05 && bytes[cursor + 3] == 0x06 {
                eocd = cursor
                break
            }
            cursor -= 1
        }
        guard eocd >= 0,
              let entryCount = readUInt16(bytes, eocd + 10),
              let centralSize = readUInt32(bytes, eocd + 12),
              let centralOffset = readUInt32(bytes, eocd + 16),
              centralOffset >= 0, centralSize >= 0,
              centralOffset + centralSize <= bytes.count else {
            throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
        }

        var files: [String: Data] = [:]
        var totalBytes = 0
        var position = centralOffset
        for _ in 0..<entryCount {
            guard position + 46 <= bytes.count,
                  let signature = readUInt32(bytes, position), signature == 0x02014b50,
                  let method = readUInt16(bytes, position + 10),
                  let compressedSize = readUInt32(bytes, position + 20),
                  let uncompressedSize = readUInt32(bytes, position + 24),
                  let nameLength = readUInt16(bytes, position + 28),
                  let extraLength = readUInt16(bytes, position + 30),
                  let commentLength = readUInt16(bytes, position + 32),
                  let localOffset = readUInt32(bytes, position + 42),
                  position + 46 + nameLength <= bytes.count else {
                throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
            }
            let nameStart = position + 46
            let nameBytes = Array(bytes[nameStart..<(nameStart + nameLength)])
            let rawName = String(bytes: nameBytes, encoding: .utf8)
                ?? String(bytes: nameBytes, encoding: .isoLatin1)
                ?? ""
            let name = rawName.replacingOccurrences(of: "\\", with: "/").trimmingCharacters(in: CharacterSet(charactersIn: "/"))
            position = nameStart + nameLength + extraLength + commentLength

            if name.isEmpty || name.hasSuffix("/") { continue }
            guard compressedSize >= 0, uncompressedSize >= 0,
                  compressedSize <= maxEntryBytes, uncompressedSize <= maxEntryBytes else {
                throw XlsxError.invalid("Il file Excel è troppo grande.")
            }
            guard localOffset + 30 <= bytes.count,
                  let localSignature = readUInt32(bytes, localOffset), localSignature == 0x04034b50,
                  let localNameLength = readUInt16(bytes, localOffset + 26),
                  let localExtraLength = readUInt16(bytes, localOffset + 28) else {
                throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
            }
            let dataStart = localOffset + 30 + localNameLength + localExtraLength
            guard dataStart + compressedSize <= bytes.count else {
                throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
            }
            let raw = Data(bytes[dataStart..<(dataStart + compressedSize)])
            let contents: Data
            switch method {
            case 0:
                contents = raw
            case 8:
                contents = try inflateRaw(raw, expectedSize: uncompressedSize, limit: maxEntryBytes)
            default:
                throw XlsxError.invalid("Compressione del file Excel non supportata.")
            }
            guard contents.count <= maxEntryBytes else {
                throw XlsxError.invalid("Il file Excel è troppo grande.")
            }
            totalBytes += contents.count
            guard totalBytes <= maxTotalBytes else {
                throw XlsxError.invalid("Il file Excel è troppo grande.")
            }
            files[name] = contents
        }
        guard !files.isEmpty else {
            throw XlsxError.invalid("Il file selezionato non è un file Excel valido.")
        }
        return files
    }

    private static func inflateRaw(_ data: Data, expectedSize: Int, limit: Int) throws -> Data {
        if data.isEmpty { return Data() }
        let bufferSize = 64 * 1024
        let destination = UnsafeMutablePointer<UInt8>.allocate(capacity: bufferSize)
        defer { destination.deallocate() }
        var output = Data()
        if expectedSize > 0 {
            output.reserveCapacity(min(expectedSize, limit))
        }

        var failed = false
        data.withUnsafeBytes { rawBuffer in
            guard let sourceBase = rawBuffer.bindMemory(to: UInt8.self).baseAddress else {
                failed = true
                return
            }
            var stream = compression_stream(
                dst_ptr: destination,
                dst_size: 0,
                src_ptr: sourceBase,
                src_size: 0,
                state: nil
            )
            let initStatus = compression_stream_init(&stream, COMPRESSION_STREAM_DECODE, COMPRESSION_ZLIB)
            guard initStatus == COMPRESSION_STATUS_OK else {
                failed = true
                return
            }
            defer { compression_stream_destroy(&stream) }
            stream.src_ptr = sourceBase
            stream.src_size = data.count
            while true {
                stream.dst_ptr = destination
                stream.dst_size = bufferSize
                let status = compression_stream_process(&stream, Int32(COMPRESSION_STREAM_FINALIZE.rawValue))
                if status == COMPRESSION_STATUS_ERROR {
                    failed = true
                    return
                }
                let produced = bufferSize - stream.dst_size
                if produced > 0 {
                    output.append(contentsOf: UnsafeBufferPointer(start: destination, count: produced))
                    if output.count > limit {
                        failed = true
                        return
                    }
                }
                if status == COMPRESSION_STATUS_END {
                    return
                }
                if stream.src_size == 0 && produced == 0 {
                    failed = true
                    return
                }
            }
        }
        if failed {
            throw XlsxError.invalid("Contenuto Excel non valido.")
        }
        return output
    }

    private static func readUInt16(_ bytes: [UInt8], _ offset: Int) -> Int? {
        guard offset >= 0, offset + 2 <= bytes.count else { return nil }
        return Int(bytes[offset]) | (Int(bytes[offset + 1]) << 8)
    }

    private static func readUInt32(_ bytes: [UInt8], _ offset: Int) -> Int? {
        guard offset >= 0, offset + 4 <= bytes.count else { return nil }
        let value = UInt32(bytes[offset])
            | (UInt32(bytes[offset + 1]) << 8)
            | (UInt32(bytes[offset + 2]) << 16)
            | (UInt32(bytes[offset + 3]) << 24)
        return Int(value)
    }
}

private extension Data {
    mutating func appendUInt16(_ value: UInt16) {
        var little = value.littleEndian
        Swift.withUnsafeBytes(of: &little) { buffer in
            self.append(contentsOf: buffer.bindMemory(to: UInt8.self))
        }
    }

    mutating func appendUInt32(_ value: UInt32) {
        var little = value.littleEndian
        Swift.withUnsafeBytes(of: &little) { buffer in
            self.append(contentsOf: buffer.bindMemory(to: UInt8.self))
        }
    }
}

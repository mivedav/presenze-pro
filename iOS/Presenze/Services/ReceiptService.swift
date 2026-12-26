import Foundation
import UIKit
import SwiftData

struct ReceiptService {
    static func nextReceiptNumber(context: ModelContext) -> String {
        let year = Calendar.current.component(.year, from: .now)
        let descriptor = FetchDescriptor<Payment>()
        let payments = (try? context.fetch(descriptor)) ?? []
        let count = payments.filter { $0.receiptNumber.contains("-\(year)-") }.count + 1
        return String(format: "RIC-%d-%04d", year, count)
    }

    static func receiptPDF(
        payment: Payment,
        businessName: String,
        location: Location?,
        member: Member?
    ) -> Data {
        let pageSize = CGSize(width: 595, height: 842)
        let margin: CGFloat = 48
        let renderer = UIGraphicsPDFRenderer(bounds: CGRect(origin: .zero, size: pageSize))

        return renderer.pdfData { context in
            context.beginPage()
            var y: CGFloat = margin

            func draw(
                _ text: String,
                font: UIFont,
                color: UIColor = .black,
                alignment: NSTextAlignment = .left,
                width: CGFloat? = nil
            ) {
                let paragraph = NSMutableParagraphStyle()
                paragraph.alignment = alignment
                let attributes: [NSAttributedString.Key: Any] = [
                    .font: font,
                    .foregroundColor: color,
                    .paragraphStyle: paragraph
                ]
                let availableWidth = width ?? (pageSize.width - margin * 2)
                let bounding = text.boundingRect(
                    with: CGSize(width: availableWidth, height: .greatestFiniteMagnitude),
                    options: [.usesLineFragmentOrigin],
                    attributes: attributes,
                    context: nil
                )
                text.draw(
                    in: CGRect(x: margin, y: y, width: availableWidth, height: bounding.height + 4),
                    withAttributes: attributes
                )
                y += bounding.height + 10
            }

            draw(businessName, font: .boldSystemFont(ofSize: 24), color: UIColor(red: 0.06, green: 0.36, blue: 0.34, alpha: 1))
            draw("Ricevuta di pagamento", font: .systemFont(ofSize: 15), color: .darkGray)
            y += 10
            draw("Numero: \(payment.receiptNumber)", font: .boldSystemFont(ofSize: 14))
            draw("Data: \(payment.date.shortDate) \(payment.date.shortTime)", font: .systemFont(ofSize: 13), color: .darkGray)
            if let location {
                draw("Sede: \(location.name)", font: .systemFont(ofSize: 13), color: .darkGray)
                if !location.fullAddress.isEmpty {
                    draw(location.fullAddress, font: .systemFont(ofSize: 12), color: .gray)
                }
            }
            y += 12

            let line = UIBezierPath()
            line.move(to: CGPoint(x: margin, y: y))
            line.addLine(to: CGPoint(x: pageSize.width - margin, y: y))
            line.lineWidth = 1
            UIColor.lightGray.setStroke()
            line.stroke()
            y += 20

            draw("Cliente", font: .boldSystemFont(ofSize: 13), color: .darkGray)
            draw(member?.fullName ?? (payment.note.isEmpty ? "Ospite" : payment.note), font: .systemFont(ofSize: 17))
            y += 8
            draw("Descrizione", font: .boldSystemFont(ofSize: 13), color: .darkGray)
            draw(payment.kindDescription + (payment.note.isEmpty ? "" : " · \(payment.note)"), font: .systemFont(ofSize: 15))
            y += 8
            draw("Metodo di pagamento", font: .boldSystemFont(ofSize: 13), color: .darkGray)
            draw(payment.method.title, font: .systemFont(ofSize: 15))
            y += 20

            draw("Totale", font: .boldSystemFont(ofSize: 14), color: .darkGray)
            draw(payment.amount.euro, font: .boldSystemFont(ofSize: 28), color: UIColor(red: 0.06, green: 0.36, blue: 0.34, alpha: 1))

            y = pageSize.height - margin - 70
            draw("Documento generato da \(AppInfo.name).", font: .systemFont(ofSize: 10), color: .gray)
            draw("Ricevuta interna non valida ai fini fiscali.", font: .systemFont(ofSize: 10), color: .gray)
        }
    }

    static func reportPDF(
        businessName: String,
        from: Date,
        to: Date,
        total: Double,
        entries: Int,
        average: Double,
        methodTotals: [MethodTotal],
        locationTotals: [LocationRevenue]
    ) -> Data {
        let pageSize = CGSize(width: 595, height: 842)
        let margin: CGFloat = 48
        let renderer = UIGraphicsPDFRenderer(bounds: CGRect(origin: .zero, size: pageSize))

        return renderer.pdfData { context in
            context.beginPage()
            var y: CGFloat = margin

            func draw(_ text: String, font: UIFont, color: UIColor = .black) {
                let attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: color]
                let width = pageSize.width - margin * 2
                let bounding = text.boundingRect(
                    with: CGSize(width: width, height: .greatestFiniteMagnitude),
                    options: [.usesLineFragmentOrigin],
                    attributes: attributes,
                    context: nil
                )
                text.draw(in: CGRect(x: margin, y: y, width: width, height: bounding.height + 4), withAttributes: attributes)
                y += bounding.height + 10
            }

            draw(businessName, font: .boldSystemFont(ofSize: 24), color: UIColor(red: 0.06, green: 0.36, blue: 0.34, alpha: 1))
            draw("Report incassi", font: .systemFont(ofSize: 15), color: .darkGray)
            draw("Periodo: \(from.shortDate) – \(to.shortDate)", font: .systemFont(ofSize: 13), color: .darkGray)
            y += 12

            draw("Totale incassato", font: .boldSystemFont(ofSize: 14), color: .darkGray)
            draw(total.euro, font: .boldSystemFont(ofSize: 30), color: UIColor(red: 0.06, green: 0.36, blue: 0.34, alpha: 1))
            draw("Ingressi registrati: \(entries)", font: .systemFont(ofSize: 14))
            draw("Ticket medio: \(average.euro)", font: .systemFont(ofSize: 14))
            y += 14

            draw("Incassi per metodo", font: .boldSystemFont(ofSize: 16))
            for item in methodTotals {
                draw("\(item.method.title) · \(item.count) pagamenti", font: .systemFont(ofSize: 13), color: .darkGray)
                draw(item.amount.euro, font: .systemFont(ofSize: 16))
            }
            y += 10

            draw("Incassi per sede", font: .boldSystemFont(ofSize: 16))
            for item in locationTotals {
                draw(item.name, font: .systemFont(ofSize: 13), color: .darkGray)
                draw("\(item.amount.euro) · \(item.count) pagamenti", font: .systemFont(ofSize: 15))
            }

            y = pageSize.height - margin - 40
            draw("Report generato da \(AppInfo.name) il \(Date.now.shortDate) alle \(Date.now.shortTime).", font: .systemFont(ofSize: 10), color: .gray)
        }
    }

    static func paymentsCSV(payments: [Payment], members: [Member], locations: [Location]) -> String {
        let memberNames = Dictionary(uniqueKeysWithValues: members.map { ($0.id, $0.fullName) })
        let locationNames = Dictionary(uniqueKeysWithValues: locations.map { ($0.id, $0.name) })

        var rows: [String] = [
            "Data;Ricevuta;Cliente;Sede;Descrizione;Metodo;Importo"
        ]
        for payment in payments.sorted(by: { $0.date < $1.date }) {
            let memberName = payment.member.map { memberNames[$0.id] ?? $0.fullName } ?? (payment.note.isEmpty ? "Ospite" : payment.note)
            let locationName = payment.locationID.flatMap { locationNames[$0] } ?? "—"
            let fields = [
                "\(payment.date.shortDate) \(payment.date.shortTime)",
                payment.receiptNumber,
                memberName,
                locationName,
                payment.kindDescription + (payment.note.isEmpty ? "" : " - \(payment.note)"),
                payment.method.title,
                String(format: "%.2f", payment.amount).replacingOccurrences(of: ".", with: ",")
            ]
            rows.append(fields.map(escapeCSV).joined(separator: ";"))
        }
        return "\u{FEFF}" + rows.joined(separator: "\r\n")
    }

    static func temporaryFile(data: Data, name: String, ext: String) -> URL? {
        let safeName = name.replacingOccurrences(of: " ", with: "-").lowercased()
        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("\(safeName)-\(UUID().uuidString.prefix(6)).\(ext)")
        do {
            try data.write(to: url, options: .atomic)
            return url
        } catch {
            return nil
        }
    }

    private static func escapeCSV(_ value: String) -> String {
        let cleaned = value.replacingOccurrences(of: "\"", with: "\"\"")
        return "\"\(cleaned)\""
    }
}

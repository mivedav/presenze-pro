import Foundation
import SwiftData

enum SeedData {
    static func seedIfNeeded(context: ModelContext, app: AppState) {
        guard app.demoDataEnabled, !app.demoSeedDone else { return }
        seedDemo(context: context, app: app)
        app.demoSeedDone = true
    }

    static func seedDemo(context: ModelContext, app: AppState) {
        let calendar = Calendar.current
        let now = Date.now

        let centro = Location(
            name: "Sede Centro",
            address: "Via Roma 12",
            city: "Milano",
            postalCode: "20121",
            phone: "02 1234567",
            email: "centro@presenzepro.it",
            colorHex: "#0E7C6B",
            openingHours: "Lun-Ven 07:00-22:00 · Sab 09:00-18:00",
            singleEntryPrice: 12
        )
        let nord = Location(
            name: "Sede Nord",
            address: "Corso Italia 45",
            city: "Monza",
            postalCode: "20900",
            phone: "039 7654321",
            email: "nord@presenzepro.it",
            colorHex: "#2563EB",
            openingHours: "Lun-Ven 08:00-21:00 · Sab 09:00-13:00",
            singleEntryPrice: 10
        )
        context.insert(centro)
        context.insert(nord)

        let salaFunzionale = Room(name: "Sala Funzionale", capacity: 14, location: centro)
        let salaYoga = Room(name: "Sala Yoga", capacity: 18, location: centro)
        let salaCycling = Room(name: "Sala Cycling", capacity: 12, location: nord)
        let salaPilates = Room(name: "Sala Pilates", capacity: 10, location: nord)
        [salaFunzionale, salaYoga, salaCycling, salaPilates].forEach { context.insert($0) }

        let marco = Instructor(firstName: "Marco", lastName: "Rossi", phone: "333 1112223", email: "marco@presenzepro.it", colorHex: "#2563EB", locationIDs: [centro.id])
        let giulia = Instructor(firstName: "Giulia", lastName: "Bianchi", phone: "333 2223334", email: "giulia@presenzepro.it", colorHex: "#9333EA", locationIDs: [centro.id, nord.id])
        let luca = Instructor(firstName: "Luca", lastName: "Verdi", phone: "333 3334445", email: "luca@presenzepro.it", colorHex: "#EA580C", locationIDs: [nord.id])
        [marco, giulia, luca].forEach { context.insert($0) }

        let pacchetto10 = MembershipPlan(name: "Pacchetto 10 ingressi", type: .credits, price: 80, credits: 10, durationDays: 0, validityDays: 180, maxFreezes: 1, colorHex: "#0E7C6B", notes: "Ideale per chi si allena 2 volte a settimana.")
        let pacchetto5 = MembershipPlan(name: "Pacchetto 5 ingressi", type: .credits, price: 45, credits: 5, durationDays: 0, validityDays: 90, maxFreezes: 0, colorHex: "#0891B2", notes: "Per iniziare senza impegno.")
        let mensile = MembershipPlan(name: "Mensile Open", type: .time, price: 60, credits: 0, durationDays: 30, validityDays: 0, maxFreezes: 1, colorHex: "#2563EB", notes: "Accesso illimitato a tutte le sedi.")
        let trimestrale = MembershipPlan(name: "Trimestrale Open", type: .time, price: 160, credits: 0, durationDays: 90, validityDays: 0, maxFreezes: 1, colorHex: "#9333EA", notes: "Tre mesi di accesso illimitato.")
        [pacchetto10, pacchetto5, mensile, trimestrale].forEach { context.insert($0) }

        let memberData: [(String, String, String)] = [
            ("Alessandro", "Conti", "347 1001001"),
            ("Beatriz", "Santos", "347 1001002"),
            ("Carla", "Moretti", "347 1001003"),
            ("Davide", "Ferrari", "347 1001004"),
            ("Elena", "Greco", "347 1001005"),
            ("Fabio", "Lombardi", "347 1001006"),
            ("Giorgia", "Rizzo", "347 1001007"),
            ("Hassan", "Amrani", "347 1001008"),
            ("Ilaria", "Gallo", "347 1001009"),
            ("Jacopo", "Conti", "347 1001010"),
            ("Karim", "Ben Salah", "347 1001011"),
            ("Laura", "Esposito", "347 1001012")
        ]

        var members: [Member] = []
        for (index, item) in memberData.enumerated() {
            let member = Member(
                firstName: item.0,
                lastName: item.1,
                phone: item.2,
                email: "\(item.0.lowercased()).\(item.1.lowercased().replacingOccurrences(of: " ", with: ""))@email.it",
                cardCode: String(format: "T-%04d", 1001 + index),
                isActive: true,
                gdprConsent: true,
                marketingConsent: index % 2 == 0
            )
            context.insert(member)
            members.append(member)
        }

        try? context.save()

        var receiptCounter = 0
        let year = calendar.component(.year, from: now)

        func sell(
            member: Member,
            plan: MembershipPlan,
            daysAgo: Int,
            creditsOverride: Int? = nil,
            method: PaymentMethod,
            location: Location
        ) -> Membership {
            let start = calendar.date(byAdding: .day, value: -daysAgo, to: now) ?? now
            let end: Date? = {
                switch plan.type {
                case .time:
                    return calendar.date(byAdding: .day, value: max(plan.durationDays, 1), to: start)
                case .credits:
                    guard plan.validityDays > 0 else { return nil }
                    return calendar.date(byAdding: .day, value: plan.validityDays, to: start)
                }
            }()
            let membership = Membership(
                member: member,
                plan: plan,
                startDate: start,
                endDate: end,
                creditsRemaining: creditsOverride ?? (plan.type == .credits ? plan.credits : 0),
                pricePaid: plan.price,
                purchasedAtLocationID: location.id,
                graceDays: plan.graceDays
            )
            context.insert(membership)
            receiptCounter += 1
            let payment = Payment(
                date: start,
                amount: plan.price,
                method: method,
                member: member,
                membership: membership,
                locationID: location.id,
                receiptNumber: String(format: "RIC-%d-%04d", year, receiptCounter),
                kind: "membership",
                note: plan.name
            )
            context.insert(payment)
            return membership
        }

        let m0 = sell(member: members[0], plan: mensile, daysAgo: 10, method: .cash, location: centro)
        let m1 = sell(member: members[1], plan: pacchetto10, daysAgo: 20, creditsOverride: 7, method: .card, location: centro)
        let m2 = sell(member: members[2], plan: trimestrale, daysAgo: 80, method: .bankTransfer, location: nord)
        _ = sell(member: members[3], plan: mensile, daysAgo: 40, method: .cash, location: centro)
        _ = sell(member: members[4], plan: pacchetto5, daysAgo: 50, creditsOverride: 0, method: .card, location: nord)
        let m5 = sell(member: members[5], plan: pacchetto10, daysAgo: 5, creditsOverride: 9, method: .cash, location: centro)
        let m6 = sell(member: members[6], plan: mensile, daysAgo: 3, method: .card, location: nord)
        let m7 = sell(member: members[7], plan: trimestrale, daysAgo: 85, method: .cash, location: centro)
        let m8 = sell(member: members[8], plan: pacchetto5, daysAgo: 15, creditsOverride: 3, method: .card, location: centro)
        let m9 = sell(member: members[9], plan: mensile, daysAgo: 25, method: .cash, location: centro)
        let m11 = sell(member: members[11], plan: mensile, daysAgo: 1, method: .bankTransfer, location: nord)

        try? context.save()

        let activeMemberships: [(Member, Membership, UUID)] = [
            (members[0], m0, centro.id),
            (members[1], m1, centro.id),
            (members[2], m2, nord.id),
            (members[5], m5, centro.id),
            (members[6], m6, nord.id),
            (members[7], m7, centro.id),
            (members[8], m8, centro.id),
            (members[9], m9, centro.id),
            (members[11], m11, nord.id)
        ]

        for (index, entry) in activeMemberships.enumerated() {
            for day in [0, 1, 2, 4, 5] where (index + day) % 2 == 0 {
                guard let dayDate = calendar.date(byAdding: .day, value: -day, to: now) else { continue }
                let hour = 8 + ((index * 3 + day) % 11)
                let minute = (index * 7 + day * 5) % 60
                guard let stamp = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: dayDate) else { continue }
                guard stamp <= now else { continue }
                let checkIn = CheckIn(
                    date: stamp,
                    kind: index % 3 == 0 ? .course : .membership,
                    member: entry.0,
                    membership: entry.1,
                    locationID: entry.2,
                    operatorName: "Reception"
                )
                context.insert(checkIn)
            }
        }

        let functional = Course(name: "Functional Training", details: "Allenamento ad alta intensità a corpo libero e con piccoli attrezzi.", colorHex: "#0E7C6B", location: centro, room: salaFunzionale, instructor: marco, capacity: 14, durationMinutes: 60, weekday: 2, startHour: 18, startMinute: 0)
        let yoga = Course(name: "Hatha Yoga", details: "Lezione dolce per mobilità, respirazione e rilassamento.", colorHex: "#9333EA", location: centro, room: salaYoga, instructor: giulia, capacity: 18, durationMinutes: 75, weekday: 3, startHour: 19, startMinute: 0)
        let pilates = Course(name: "Pilates Matwork", details: "Controllo posturale e rinforzo del core.", colorHex: "#0891B2", location: nord, room: salaPilates, instructor: giulia, capacity: 10, durationMinutes: 55, weekday: 4, startHour: 10, startMinute: 0)
        let spinning = Course(name: "Spinning", details: "Ciclismo indoor a ritmo di musica.", colorHex: "#EA580C", location: nord, room: salaCycling, instructor: luca, capacity: 12, durationMinutes: 50, weekday: 5, startHour: 18, startMinute: 30)
        let ginnastica = Course(name: "Ginnastica Dolce", details: "Attività a basso impatto per tutte le età.", colorHex: "#65A30D", location: centro, room: salaYoga, instructor: giulia, capacity: 18, durationMinutes: 50, weekday: 6, startHour: 10, startMinute: 30)
        let courses = [functional, yoga, pilates, spinning, ginnastica]
        courses.forEach { context.insert($0) }
        try? context.save()

        for course in courses {
            _ = SchedulingService.generateSessions(for: course, weeks: 3, context: context)
        }

        let allSessions = (try? context.fetch(FetchDescriptor<CourseSession>())) ?? []
        var bookedKeys = Set<String>()

        for (courseIndex, course) in courses.enumerated() {
            let upcoming = allSessions
                .filter { $0.course?.id == course.id && !$0.isCancelled && $0.startDate >= now }
                .sorted { $0.startDate < $1.startDate }
                .prefix(2)

            for session in upcoming {
                for offset in 0..<4 {
                    let member = members[(courseIndex * 3 + offset) % members.count]
                    guard member.isActive else { continue }
                    let key = "\(session.id.uuidString)-\(member.id.uuidString)"
                    guard !bookedKeys.contains(key) else { continue }
                    bookedKeys.insert(key)
                    let booking = Booking(
                        createdAt: now.addingTimeInterval(Double(-offset * 60)),
                        status: .confirmed,
                        session: session,
                        member: member
                    )
                    context.insert(booking)
                }
            }
        }

        try? context.save()
        AuditService.log("Dati demo", details: "Caricamento dati dimostrativi", actor: "Sistema", context: context)

        if app.selectedLocationID == nil {
            app.selectedLocationID = centro.id
        }
    }
}

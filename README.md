# Presenze Pro

[![iOS CI](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml)

App nativa iOS/iPadOS in **SwiftUI + SwiftData** per la gestione di presenze, abbonamenti, ingressi e corsi di una attività con più sedi (palestre, studi, centri sportivi, coworking, sale corsi).

- Interfaccia completamente in **italiano**, importi in **euro**.
- **Solo dati locali** sul dispositivo: nessun server, nessun account, nessun tracciamento.
- Nessuna dipendenza esterna: solo framework Apple (SwiftUI, SwiftData, Charts, VisionKit, LocalAuthentication, UserNotifications, CoreImage, PDFKit/UIKit).
- Target **iOS 17+**, universale **iPhone + iPad**.

> La guida passo passo per trasferire il progetto sul Mac, generare il progetto Xcode e compilarlo è in **[MAC_BUILD.md](MAC_BUILD.md)**.
> Per pubblicare su GitHub e compilare automaticamente in cloud (GitHub Actions o Codemagic) vedi **[CI_SETUP.md](CI_SETUP.md)**.

---

## Funzionalità

### Dashboard
- KPI in tempo reale: incasso di oggi, ingressi di oggi, abbonamenti attivi, abbonamenti in scadenza.
- Grafico incassi degli ultimi 7 giorni (Swift Charts).
- Avvisi su abbonamenti in scadenza e crediti in esaurimento, con accesso diretto alla scheda iscritto.
- Lezioni di oggi e azioni rapide: nuovo iscritto, ingresso singolo, nuovo abbonamento.
- Filtro per sede (tutte le sedi / singola sede).

### Check-in
- Ricerca manuale per nome, cognome, telefono o codice tessera.
- Scansione **QR** della tessera con la fotocamera (VisionKit `DataScannerViewController`), con fallback su iPad/simulatore.
- Verifica automatica dell'abbonamento valido per la sede selezionata.
- Registrazione ingresso con scalatura crediti (piani a ingressi) o ingressi illimitati (piani a tempo).
- Blocco ingressi duplicati nello stesso giorno e nella stessa sede (configurabile).
- Vendita al banco di ingresso singolo (iscritto o ospite) e nuovo abbonamento.
- Elenco degli ingressi di oggi per sede.

### Iscritti
- Anagrafica completa: nome, contatti, data di nascita, codice fiscale, note.
- Tessera con codice univoco, generazione automatica e **QR code** visualizzabile a schermo.
- Sedi abilitate per singolo iscritto, consensi GDPR e marketing.
- Filtri: tutti, attivi, in scadenza, senza abbonamento.
- Scheda iscritto con abbonamenti, ultimi ingressi, pagamenti (con esportazione ricevuta PDF), prenotazioni corsi.
- Azioni: check-in, vendita/rinnovo abbonamento, ingresso singolo, sospensione/riattivazione, annullamento, modifica, eliminazione.

### Abbonamenti e listino
- Piani **a ingressi** (crediti + validità opzionale) e **a tempo** (durata in giorni).
- Prezzo, tolleranza di scadenza (giorni di grazia), numero di sospensioni incluse, sedi valide, colore, note.
- Stato abbonamento calcolato in tempo reale: attivo, in scadenza, scaduto, esaurito, sospeso, annullato.
- Sospensione con congelamento dei giorni e riattivazione con proroga automatica della scadenza.
- Annullamento con conservazione dello storico.
- Elenco abbonamenti con filtri e azioni rapide.

### Calendario e corsi
- Calendario settimanale per sede con lezioni del giorno.
- Corsi ricorrenti: giorno della settimana, orario, durata, sala, istruttore, capienza, colore.
- Generazione automatica delle lezioni per le prossime settimane.
- Controllo conflitti in tempo reale: sovrapposizione sala, sovrapposizione istruttore, sovrapposizione iscritto.
- Prenotazioni con **lista d'attesa** automatica quando la lezione è completa e promozione del primo in attesa in caso di annullamento.
- Segna presente / assente, annulla lezione.
- Anagrafica istruttori con sedi di attività.

### Report e incassi
- Periodi: oggi, 7 giorni, mese, anno, intervallo personalizzato.
- Filtro per sede.
- KPI: incasso totale, ingressi, abbonamenti venduti, ingressi singoli, ticket medio, nuovi iscritti.
- Ripartizione incassi per metodo di pagamento e per sede.
- Occupazione delle lezioni con percentuale media.
- **Esportazione CSV** degli incassi (separatore `;`, compatibile con Excel italiano) e **report PDF** condivisibile.

### Impostazioni e sicurezza
- Nome attività e operatore in turno.
- Gestione sedi e sale (capienza, indirizzo, orari, prezzo ingresso singolo, colore).
- Staff e ruoli (titolare, reception, istruttore).
- Notifiche locali per scadenza abbonamenti (preavviso configurabile) e crediti bassi.
- Blocco app con **PIN a 4 cifre** salvato come hash SHA-256 nel Portachiavi e sblocco con **Face ID / Touch ID**.
- **Backup completo** in JSON (esporta/importa) e azzeramento dati.
- Caricamento **dati dimostrativi** (2 sedi, 4 sale, 3 istruttori, 4 piani, 12 iscritti, abbonamenti, pagamenti, ingressi, 5 corsi con lezioni e prenotazioni).
- Registro attività (audit log) di check-in, vendite, sospensioni e modifiche.

---

## Requisiti

- Mac con **macOS Sonoma 14 o successivo**.
- **Xcode 15 o successivo** (gratuito dall'App Store).
- **Homebrew** e **XcodeGen** per generare il progetto (vedi `MAC_BUILD.md`).
- Per il test su dispositivo fisico: Apple ID personale (gratuito) o account Apple Developer.
- La scansione QR con fotocamera funziona solo su iPhone/iPad reali; nel simulatore si usa la ricerca manuale.

---

## Struttura del progetto

```
Presenze/
├── project.yml                  # Configurazione XcodeGen
├── MAC_BUILD.md                 # Guida al build su Mac
├── CI_SETUP.md                  # GitHub + GitHub Actions / Codemagic
├── codemagic.yaml               # Workflow Codemagic (build, test, TestFlight)
├── .github/workflows/ci.yml     # Workflow GitHub Actions
├── README.md
├── Presenze/
│   ├── App/
│   │   ├── PresenzeApp.swift    # Entry point, ModelContainer SwiftData
│   │   ├── AppState.swift       # Preferenze, PIN, toast, blocco app
│   │   └── RootView.swift       # Onboarding / blocco / tab principali
│   ├── Core/
│   │   ├── Theme.swift          # Palette e colori di stato
│   │   ├── Extensions.swift     # Formattazione euro/date, helper
│   │   ├── Components.swift     # Componenti UI riutilizzabili
│   │   ├── KeychainStore.swift  # Portachiavi per hash PIN
│   │   └── BiometricAuth.swift  # Face ID / Touch ID
│   ├── Models/                  # @Model SwiftData
│   │   ├── Enums.swift
│   │   ├── Location.swift       # Location, Room
│   │   ├── Member.swift
│   │   ├── Membership.swift     # MembershipPlan, Membership
│   │   ├── Activity.swift       # CheckIn, Payment, AuditLog
│   │   └── Course.swift         # Instructor, Course, CourseSession, Booking, StaffUser
│   ├── Services/
│   │   ├── CheckInService.swift
│   │   ├── SubscriptionService.swift
│   │   ├── SchedulingService.swift
│   │   ├── ReportingService.swift
│   │   ├── ReceiptService.swift # Ricevute PDF, report PDF, CSV
│   │   ├── QRService.swift
│   │   ├── NotificationService.swift
│   │   ├── BackupService.swift
│   │   ├── SeedData.swift
│   │   └── AppError.swift       # Errori localizzati + AuditService
│   ├── Features/
│   │   ├── Onboarding/          # OnboardingView, LockView
│   │   ├── Dashboard/
│   │   ├── CheckIn/             # CheckInView, CheckInSheet, SellViews, ScannerView
│   │   ├── Members/             # MembersView, MemberDetailView, MemberFormView, MemberPickerSheet
│   │   ├── Subscriptions/       # PlansView, MembershipsView
│   │   ├── Calendar/            # CalendarView, SessionDetailView, SessionFormView
│   │   ├── Courses/             # CoursesView, InstructorsView
│   │   ├── Reports/
│   │   └── Settings/            # SettingsView, LocationsView (sedi, sale, staff)
│   └── Resources/
│       ├── Info.plist
│       └── Assets.xcassets      # AppIcon, AccentColor
└── PresenzeTests/               # Test unitari (XCTest, SwiftData in memoria)
```

---

## Primo avvio

1. **Onboarding** in due passaggi: nome attività, prima sede, città, prezzo ingresso singolo; poi PIN (opzionale ma consigliato), Face ID/Touch ID, notifiche e dati dimostrativi.
2. Alla fine dell'onboarding viene creata la prima sede e, se selezionato, caricato il dataset dimostrativo.
3. L'app si blocca con PIN/biometria quando torna in background e all'apertura.

Per ripartire da zero: **Altro → Impostazioni → Azzera tutti i dati**.

---

## Regole di business principali

| Area | Regola |
|---|---|
| Check-in con abbonamento a ingressi | Scala 1 credito; se i crediti sono 0 l'abbonamento risulta esaurito. |
| Check-in con abbonamento a tempo | Nessun consumo di crediti; valido fino alla scadenza (+ giorni di grazia). |
| Doppio ingresso | Bloccato se l'iscritto ha già un ingresso oggi nella stessa sede (opzione attiva di default). |
| Sede | Un abbonamento è valido solo nelle sedi previste dal piano (nessuna selezione = tutte le sedi). |
| Ingresso singolo | Crea un pagamento con ricevuta e un check-in; può essere venduto anche a un ospite senza anagrafica. |
| Sospensione | Consente di congelare l'abbonamento; alla riattivazione i giorni di sospensione vengono aggiunti alla scadenza. Numero massimo di sospensioni definito dal piano. |
| Scadenza | Un abbonamento è "in scadenza" quando mancano 7 giorni o meno; "scaduto" dopo la fine dei giorni di grazia. |
| Prenotazioni corsi | Controllo sovrapposizione oraria dell'iscritto; se la lezione è piena l'iscritto va in lista d'attesa; l'annullamento di un confermato promuove il primo in attesa. |
| Conflitti lezione | Sala e istruttore non possono essere impegnati in due lezioni sovrapposte. |

---

## Dati, privacy e backup

- Tutti i dati sono salvati in un database **SwiftData locale** sul dispositivo.
- Il PIN non è mai salvato in chiaro: viene memorizzato solo l'hash SHA-256 nel **Portachiavi** (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
- Non vengono effettuate richieste di rete.
- Il backup JSON include l'intero database (esclusi PIN e preferenze locali) e può essere esportato/importato da **Impostazioni → Backup e dati**.
- Le ricevute e i report PDF sono generati localmente e condivisi tramite il foglio di condivisione di iOS.

> **Nota fiscale**: le ricevute generate sono documenti interni di cortesia ("Ricevuta interna non valida ai fini fiscali"). Per la normativa fiscale italiana (corrispettivi elettronici, fatturazione) utilizzare i canali previsti.

---

## Compilazione in cloud (GitHub Actions / Codemagic)

- **GitHub Actions**: `.github/workflows/ci.yml` genera il progetto con XcodeGen, compila per simulatore e dispositivo (senza firma) ed esegue i test su un runner macOS. Nessun segreto richiesto.
- **Codemagic**: `codemagic.yaml` contiene il workflow `ios-ci` (build + test) e il workflow opzionale `ios-testflight` per firmare e pubblicare su TestFlight.

Istruzioni complete, comandi per il primo push e configurazione della firma: **[CI_SETUP.md](CI_SETUP.md)**.

---

## Test

I test unitari usano uno store SwiftData in memoria e coprono:

- `CheckInServiceTests`: scalatura crediti, piani a tempo, blocco duplicati, assenza abbonamento, crediti esauriti, sede errata, ingresso ospite, filtri ingressi di oggi.
- `SubscriptionServiceTests`: vendita, scadenze, giorni di grazia, avvisi di scadenza, sospensione/riattivazione con proroga, annullamento, scelta miglior abbonamento.
- `SchedulingServiceTests`: generazione lezioni, conflitti sala/istruttore, capienza e lista d'attesa con promozione, sovrapposizione iscritto, presenze/assenze.
- `ReportingServiceTests`: filtri, totali, ticket medio, ripartizione per metodo e sede, andamento giornaliero, conteggio ingressi, occupazione.
- `BackupServiceTests`: round-trip esporta/importa e rifiuto di file non validi.

Esecuzione da terminale (dopo `xcodegen generate`):

```bash
xcodebuild test -project Presenze.xcodeproj -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

(oppure `Cmd+U` in Xcode; scegliere un simulatore disponibile nella propria installazione).

---

## Limiti noti

- La scansione QR richiede un dispositivo con fotocamera; nel simulatore è disponibile solo la ricerca manuale.
- Le notifiche locali richiedono il permesso dell'utente e vengono pianificate all'avvio/ritorno in foreground dell'app.
- L'app non gestisce corrispettivi elettronici né sincronizzazione multi-dispositivo (per scelta: dati solo locali).
- Il progetto è stato generato e revisionato senza compilatore Swift: in `MAC_BUILD.md` è descritto il ciclo rapido di correzione in caso di errori di compilazione alla prima build.
